#!/usr/bin/env python3
# pylint: skip-file
"""Automated GitHub Pull Request Generator for PFETL Household.

Owns
----
- Extraction of release notes from CHANGELOG.md for target version (including prereleases).
- Optional Gradle verification summary (verifyFast / verifyFull) for Android, KMP, and Desktop.
- Generation of structured GitHub Markdown PR title and body.
- Idempotent PR creation and updating using the GitHub CLI (gh).
- Configurable source and target branches (defaults: dev -> master).
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
import tempfile
import time
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, cast

from rich.console import Console
from rich.panel import Panel
from rich.syntax import Syntax

console = Console()

if sys.platform == "win32":
    reconfig_out = getattr(sys.stdout, "reconfigure", None)
    if callable(reconfig_out):
        reconfig_out(encoding="utf-8", errors="replace")
    reconfig_err = getattr(sys.stderr, "reconfigure", None)
    if callable(reconfig_err):
        reconfig_err(encoding="utf-8", errors="replace")


def get_project_root() -> Path:
    """Find project root by inspecting parents for Gradle/Yarn markers."""
    current = Path(__file__).resolve().parent
    for p in [current, *current.parents]:
        if (
            (p / "settings.gradle.kts").exists()
            or (p / "package.json").exists()
            or (p / "CHANGELOG.md").exists()
        ):
            return p
    return current.parent


def is_prerelease_version(version: str) -> bool:
    """Return True when version carries a SemVer prerelease suffix."""
    clean = version.lstrip("v").split("+", 1)[0]
    return "-" in clean


def parse_changelog(filepath: Path) -> list[dict[str, str]]:
    """Parse CHANGELOG.md and extract release sections."""
    content = filepath.read_text(encoding="utf-8")

    header_pattern = re.compile(
        r"^#{2,3}\s+(?:\[(?P<ver_bracket>v?\d+\.\d+\.\d+[^\s\]]*)\]|(?P<ver_plain>v?\d+\.\d+\.\d+[^\s\(]*))",
        re.MULTILINE,
    )

    matches = list(header_pattern.finditer(content))
    releases: list[dict[str, str]] = []

    for i, match in enumerate(matches):
        version = (match.group("ver_bracket") or match.group("ver_plain")).strip()
        start_idx = match.start()
        end_idx = matches[i + 1].start() if i + 1 < len(matches) else len(content)

        raw_body = content[start_idx:end_idx].strip()
        body = "## " + raw_body[4:] if raw_body.startswith("### ") else raw_body

        releases.append({"version": version, "body": body})

    return releases


def _gradle_wrapper(root_dir: Path) -> str:
    bat = root_dir / "gradlew.bat"
    if sys.platform == "win32" and bat.exists():
        return str(bat)
    return str(root_dir / "gradlew")


def run_gradle_verification(root_dir: Path, tasks: list[str]) -> dict[str, Any]:
    """Run Gradle verification tasks and capture pass/fail + duration."""
    wrapper = _gradle_wrapper(root_dir)
    started = time.monotonic()
    cmd = [wrapper, *tasks, "--console=plain"]
    proc = subprocess.run(
        cmd,
        cwd=root_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    duration = time.monotonic() - started
    return {
        "tasks": tasks,
        "passed": proc.returncode == 0,
        "duration_seconds": duration,
        "timestamp": datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC"),
    }


def format_verification_markdown(
    verification: dict[str, Any] | None,
    version_str: str,
    head_branch: str,
    base_branch: str,
) -> str:
    """Format PFETL Household verification status into a GitHub Markdown section."""
    release_kind = "Prerelease Checkpoint" if is_prerelease_version(version_str) else "Milestone Release"
    if verification is None:
        return "\n".join(
            [
                "---",
                "## 🛡️ Verification Summary",
                "",
                f"- **Release Type:** `{release_kind}` (`v{version_str}`)",
                f"- **Branch Flow:** `{head_branch}` ➔ `{base_branch}`",
                "- **Gradle Gates:** `verifyFast`, `verifyFull` (pass `--re-audit` to execute inline before PR creation)",
            ]
        )

    passed = bool(verification.get("passed", False))
    duration = float(verification.get("duration_seconds", 0.0))
    timestamp = str(verification.get("timestamp", "N/A"))
    tasks = cast(list[str], verification.get("tasks", ["verifyFast", "verifyFull"]))
    badge = "✅ PASS" if passed else "❌ FAIL"

    return "\n".join(
        [
            "---",
            "## 🛡️ Verification Summary",
            "",
            "| Gate | Duration | Status |",
            "| :--- | :---: | :---: |",
            f"| `{' '.join(tasks)}` | {duration:.2f}s | {badge} |",
            "",
            f"> **Release Type:** `{release_kind}` (`v{version_str}`)  ",
            f"> **Verified At:** `{timestamp}`  ",
            f"> **Branch Flow:** `{head_branch}` ➔ `{base_branch}`",
        ]
    )


def check_gh_cli() -> bool:
    """Check if GitHub CLI (gh) is installed and authenticated."""
    try:
        proc = subprocess.run(
            ["gh", "auth", "status"],
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            check=False,
        )
        return proc.returncode == 0
    except FileNotFoundError:
        return False


def _inspect_branch_divergence(repo_dir: Path, head: str, base: str) -> tuple[int, int] | None:
    """Return (base_ahead, head_ahead) commits between origin/<base> and <head>, or None if unknown."""
    subprocess.run(
        ["git", "fetch", "origin", base],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    remote_base = f"origin/{base}"
    head_ref = f"origin/{head}"
    verify_head = subprocess.run(
        ["git", "rev-parse", "--verify", head_ref],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if verify_head.returncode != 0:
        head_ref = head

    proc = subprocess.run(
        ["git", "rev-list", "--left-right", "--count", f"{remote_base}...{head_ref}"],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if proc.returncode != 0:
        return None
    parts = proc.stdout.strip().split()
    if len(parts) != 2:
        return None
    try:
        return int(parts[0]), int(parts[1])
    except ValueError:
        return None


def find_existing_pr(head: str, base: str, repo_dir: Path) -> dict[str, Any] | None:
    """Check if an open pull request already exists between head and base."""
    cmd = [
        "gh",
        "pr",
        "list",
        "--head",
        head,
        "--base",
        base,
        "--state",
        "open",
        "--json",
        "number,title,url,state",
    ]
    try:
        proc = subprocess.run(
            cmd,
            cwd=repo_dir,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            check=True,
        )
        raw_output: object = json.loads(proc.stdout or "[]")
        if isinstance(raw_output, list) and raw_output:
            first_item = cast(object, raw_output[0])
            if isinstance(first_item, dict):
                return cast(dict[str, Any], first_item)
    except subprocess.CalledProcessError as e:
        console.print(
            f"[yellow]Warning: Could not query existing PRs ({e.stderr.strip() or e}).[/yellow]"
        )
    except json.JSONDecodeError as e:
        console.print(f"[yellow]Warning: Failed to parse gh pr list JSON: {e}[/yellow]")
    return None


def create_or_update_pr(
    repo_dir: Path,
    head: str,
    base: str,
    title: str,
    body: str,
    draft: bool = False,
    dry_run: bool = False,
) -> int:
    """Create a new pull request or update an existing one using gh CLI."""
    if dry_run:
        console.print(
            Panel(
                f"[bold cyan]Base Branch:[/bold cyan] {base}\n"
                f"[bold cyan]Head Branch:[/bold cyan] {head}\n"
                f"[bold cyan]PR Title:[/bold cyan]    {title}\n"
                f"[bold cyan]Mode:[/bold cyan]        [yellow]DRY-RUN PREVIEW[/yellow]\n"
                f"[dim]Draft PR:[/dim]    {'Yes' if draft else 'No'}",
                title="[bold yellow]Pull Request Preview[/bold yellow]",
                border_style="yellow",
            )
        )
        syntax = Syntax(body, "markdown", theme="monokai", line_numbers=False)
        console.print(Panel(syntax, title="Generated PR Body", border_style="cyan"))
        console.print("[green]Dry run complete. Use --run to publish PR to GitHub.[/green]")
        return 0

    if not check_gh_cli():
        console.print("[bold red]Error: GitHub CLI (gh) is not installed or authenticated.[/bold red]")
        console.print("[dim]Run 'gh auth login' to authenticate with your GitHub account.[/dim]")
        return 1

    divergence = _inspect_branch_divergence(repo_dir=repo_dir, head=head, base=base)
    if divergence is not None:
        base_ahead, head_ahead = divergence
        if base_ahead > 0:
            console.print(
                f"[yellow]Note: origin/{base} has {base_ahead} merge commit(s) ahead of {head}.[/yellow]"
            )
        if head_ahead == 0:
            console.print(
                f"[yellow]No unmerged commits on '{head}' ahead of 'origin/{base}'. Skipping PR creation.[/yellow]"
            )
            return 0

    existing_pr = find_existing_pr(head=head, base=base, repo_dir=repo_dir)

    with tempfile.NamedTemporaryFile("w", encoding="utf-8", delete=False, suffix=".md") as f:
        f.write(body)
        temp_body_path = f.name

    try:
        if existing_pr:
            pr_number = str(existing_pr.get("number", ""))
            pr_url = str(existing_pr.get("url", ""))
            console.print(f"[bold cyan]Found open PR #{pr_number}. Updating title and description...[/bold cyan]")
            cmd = [
                "gh",
                "pr",
                "edit",
                pr_number,
                "--title",
                title,
                "--body-file",
                temp_body_path,
            ]
            subprocess.run(
                cmd,
                cwd=repo_dir,
                capture_output=True,
                text=True,
                encoding="utf-8",
                errors="replace",
                check=True,
            )
            console.print(f"[bold green]✔ Successfully updated PR #{pr_number}:[/bold green] {pr_url}")
            return 0

        console.print(f"[bold cyan]Creating new pull request from '{head}' into '{base}'...[/bold cyan]")
        cmd = [
            "gh",
            "pr",
            "create",
            "--head",
            head,
            "--base",
            base,
            "--title",
            title,
            "--body-file",
            temp_body_path,
        ]
        if draft:
            cmd.append("--draft")

        proc = subprocess.run(
            cmd,
            cwd=repo_dir,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            check=True,
        )
        new_url = proc.stdout.strip()
        console.print(f"[bold green]✔ Successfully created Pull Request:[/bold green] {new_url}")
        return 0

    except subprocess.CalledProcessError as e:
        console.print(f"[bold red]✘ Failed to create/update pull request:[/bold red] {e}")
        if e.stdout and e.stdout.strip():
            console.print(f"[dim]stdout:[/dim] {e.stdout.strip()}")
        if e.stderr and e.stderr.strip():
            console.print(f"[red]stderr:[/red] {e.stderr.strip()}")
        return 1
    finally:
        Path(temp_body_path).unlink(missing_ok=True)


def main(cli_args: list[str] | None = None) -> int:
    """CLI Entrypoint for PR generation."""
    parser = argparse.ArgumentParser(
        prog="pr",
        description="Automated GitHub Pull Request Generator with Gradle Verification Summary.",
    )
    parser.add_argument(
        "--run",
        action="store_true",
        help="Execute PR creation/update on GitHub (defaults to dry-run preview if omitted).",
    )
    parser.add_argument(
        "--preview",
        "--dry-run",
        dest="dry_run",
        action="store_true",
        help="Preview PR title and body without executing GitHub API calls.",
    )
    parser.add_argument(
        "--base",
        type=str,
        default="master",
        help="Base/target branch to merge into (default: master).",
    )
    parser.add_argument(
        "--head",
        type=str,
        default="dev",
        help="Head/source branch containing release changes (default: dev).",
    )
    parser.add_argument(
        "--version",
        type=str,
        default=None,
        help="Target version to extract from CHANGELOG.md (defaults to latest entry).",
    )
    parser.add_argument(
        "--title",
        type=str,
        default=None,
        help="Custom PR title (defaults to 'Release v{version}').",
    )
    parser.add_argument(
        "--draft",
        action="store_true",
        help="Open PR as a draft.",
    )
    parser.add_argument(
        "--re-audit",
        action="store_true",
        help="Run Gradle verifyFast verifyFull before building the PR summary.",
    )

    args = parser.parse_args(cli_args)
    root_dir = get_project_root()
    changelog_path = root_dir / "CHANGELOG.md"

    if not changelog_path.exists():
        console.print(f"[bold red]Error: CHANGELOG.md not found at {changelog_path}[/bold red]")
        return 1

    releases = parse_changelog(changelog_path)
    if not releases:
        console.print("[bold red]Error: No releases parsed from CHANGELOG.md[/bold red]")
        return 1

    if args.version:
        clean_target = args.version.lstrip("v")
        target_entry = next((r for r in releases if r["version"].lstrip("v") == clean_target), None)
        if not target_entry:
            console.print(f"[bold red]Error: Version '{args.version}' not found in CHANGELOG.md[/bold red]")
            return 1
    else:
        target_entry = releases[0]

    version_str = target_entry["version"].lstrip("v")
    default_title = (
        f"Prerelease v{version_str}" if is_prerelease_version(version_str) else f"Release v{version_str}"
    )
    pr_title = args.title or default_title

    verification = (
        run_gradle_verification(root_dir, ["verifyFast", "verifyFull"]) if args.re_audit else None
    )
    verification_md = format_verification_markdown(
        verification=verification,
        version_str=version_str,
        head_branch=args.head,
        base_branch=args.base,
    )

    pr_body = f"{target_entry['body']}\n\n{verification_md}\n"
    is_dry_run = args.dry_run or not args.run

    return create_or_update_pr(
        repo_dir=root_dir,
        head=args.head,
        base=args.base,
        title=pr_title,
        body=pr_body,
        draft=args.draft,
        dry_run=is_dry_run,
    )


if __name__ == "__main__":
    sys.exit(main())
