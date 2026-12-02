#!/usr/bin/env python3
# ruff: noqa
# type: ignore
# pylint: skip-file
"""Module to parse CHANGELOG.md and publish GitHub releases (including prereleases)."""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import tempfile
from pathlib import Path

if sys.platform == "win32":
    reconfig_out = getattr(sys.stdout, "reconfigure", None)
    if callable(reconfig_out):
        reconfig_out(encoding="utf-8", errors="replace")
    reconfig_err = getattr(sys.stderr, "reconfigure", None)
    if callable(reconfig_err):
        reconfig_err(encoding="utf-8", errors="replace")


def get_project_root() -> Path:
    """Find project root by inspecting parents of this file for build/config markers."""
    current = Path(__file__).resolve().parent
    for p in [current, *current.parents]:
        if (
            (p / "settings.gradle.kts").exists()
            or (p / "package.json").exists()
            or (p / "CHANGELOG.md").exists()
        ):
            return p
    return current.parent


def is_prerelease_version(version_or_tag: str) -> bool:
    """Return True when the SemVer version/tag carries a prerelease identifier (e.g. -dev.0, -alpha.1, -rc.1)."""
    clean = version_or_tag.lstrip("v").split("+", 1)[0]
    return "-" in clean


def get_existing_git_tags(repo_dir: Path) -> set[str]:
    """Fetch all git tags from repository root."""
    try:
        result = subprocess.run(
            ["git", "tag"],
            cwd=repo_dir,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            check=True,
        )
        return set(result.stdout.strip().splitlines())
    except subprocess.CalledProcessError as e:
        print(f"Error fetching git tags: {e}")
        if e.stderr:
            print(e.stderr.strip())
        sys.exit(1)


def get_current_branch(repo_dir: Path) -> str | None:
    """Return the active branch name, or None when HEAD is detached."""
    proc = subprocess.run(
        ["git", "branch", "--show-current"],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    branch = proc.stdout.strip()
    return branch or None


def parse_changelog(filepath: Path) -> list[dict[str, str]]:
    """Parse CHANGELOG.md entries into ordered release dictionaries."""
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


def resolve_git_tag(version: str, existing_tags: set[str]) -> str | None:
    """Resolve matching tag in git tags with or without 'v' prefix."""
    clean_ver = version.lstrip("v")
    for candidate in [f"v{clean_ver}", clean_ver]:
        if candidate in existing_tags:
            return candidate
    return None


def print_release_preview(
    tag: str,
    title: str,
    body: str,
    index: int,
    total: int,
    is_prerelease: bool = False,
    target: str | None = None,
) -> None:
    separator = "=" * 80
    kind_label = "PRERELEASE" if is_prerelease else "STABLE"
    print(f"\n{separator}")
    print(f"[{index}/{total}] PREVIEW: {tag} [{kind_label}]")
    print(f"{separator}")
    print(f"• Target Git Tag   : {tag}")
    if target:
        print(f"• Target Ref       : {target}")
    print(f"• Release Title    : {title}")
    print(f"• Release Type     : {kind_label}")
    print("• Release Content  :\n")
    print(body)
    print(f"{separator}\n")


def _verify_release_visibility(repo_dir: Path, tag: str, is_draft: bool) -> None:
    """Verify release metadata on GitHub and warn if REST list indexing lags."""
    view_proc = subprocess.run(
        [
            "gh",
            "release",
            "view",
            tag,
            "--json",
            "url,isDraft,isPrerelease,targetCommitish",
        ],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if view_proc.returncode != 0:
        err = view_proc.stderr.strip() or view_proc.stdout.strip()
        print(f"[!] Warning: Could not verify release '{tag}' via gh release view: {err}")
        return

    print(f"  ↳ Release URL: https://github.com/tks18/pfetl-household/releases/tag/{tag}")
    if is_draft:
        return

    rest_proc = subprocess.run(
        ["gh", "api", "repos/{owner}/{repo}/releases", "--jq", ".[].tag_name"],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if rest_proc.returncode == 0:
        visible_tags = {line.strip() for line in rest_proc.stdout.splitlines() if line.strip()}
        if tag not in visible_tags:
            print(
                f"[!] Note: '{tag}' is published on GitHub (tag URL & 'gh release list' active), "
                "but GitHub's REST /releases index has not listed it yet. "
                "Prereleases also do not populate /releases/latest until a stable release is cut."
            )


def publish_release(
    repo_dir: Path,
    tag: str,
    title: str,
    body: str,
    is_draft: bool = False,
    is_prerelease: bool = False,
    target: str | None = None,
) -> int:
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", delete=False) as f:
        f.write(body)
        temp_notes_file = f.name

    existing = subprocess.run(
        ["gh", "release", "view", tag],
        cwd=repo_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )

    if existing.returncode == 0:
        cmd = [
            "gh",
            "release",
            "edit",
            tag,
            "--title",
            title,
            "--notes-file",
            temp_notes_file,
            "--verify-tag",
            f"--draft={'true' if is_draft else 'false'}",
            f"--prerelease={'true' if is_prerelease else 'false'}",
        ]
        if target:
            cmd.extend(["--target", target])
        action_verb = "updated"
    else:
        cmd = [
            "gh",
            "release",
            "create",
            tag,
            "--title",
            title,
            "--notes-file",
            temp_notes_file,
            "--verify-tag",
        ]
        if target:
            cmd.extend(["--target", target])
        if is_draft:
            cmd.append("--draft")
        if is_prerelease:
            cmd.extend(["--prerelease", "--latest=false"])
        elif not is_draft:
            cmd.append("--latest")
        action_verb = "released"

    flags: list[str] = []
    if is_prerelease:
        flags.append("prerelease")
    if is_draft:
        flags.append("draft")
    suffix = f" ({', '.join(flags)})" if flags else ""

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
        print(f"✔ Successfully {action_verb} {tag}{suffix}")
        if proc.stdout.strip():
            print(f"  {proc.stdout.strip()}")
        _verify_release_visibility(repo_dir, tag, is_draft=is_draft)
        return 0
    except subprocess.CalledProcessError as e:
        print(f"✘ Failed to publish release for {tag}: {e}")
        if e.stdout and e.stdout.strip():
            print(f"  stdout: {e.stdout.strip()}")
        if e.stderr and e.stderr.strip():
            print(f"  stderr: {e.stderr.strip()}")
        return e.returncode or 1
    finally:
        Path(temp_notes_file).unlink(missing_ok=True)


def run_release_cli(cli_args: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="release",
        description="Release manager: publish prerelease or milestone tags with changelog to GitHub",
    )
    parser.add_argument(
        "--run",
        action="store_true",
        help="Execute release creation on GitHub (dry-run if omitted)",
    )
    parser.add_argument(
        "--latest",
        action="store_true",
        help="Automatically pick the most recent/top version from CHANGELOG.md",
    )
    parser.add_argument(
        "--single",
        type=str,
        metavar="VERSION",
        help="Target a specific version to release (e.g., --single 0.1.0-dev.0)",
    )
    parser.add_argument(
        "--draft",
        action="store_true",
        help="Create release as a Draft on GitHub",
    )
    parser.add_argument(
        "--prerelease",
        dest="prerelease_override",
        action="store_const",
        const=True,
        default=None,
        help="Force mark GitHub release as a prerelease (default: auto-detected from SemVer tag)",
    )
    parser.add_argument(
        "--no-prerelease",
        dest="prerelease_override",
        action="store_const",
        const=False,
        help="Force mark GitHub release as non-prerelease",
    )
    parser.add_argument(
        "--preview",
        nargs="?",
        const="LATEST",
        metavar="VERSION",
        help="Preview full notes. Pass a version or leave blank/combine with --latest for newest",
    )
    parser.add_argument(
        "--preview-all",
        action="store_true",
        help="Display the full content preview for all releases",
    )
    parser.add_argument(
        "--interactive",
        action="store_true",
        help="Prompt for confirmation [y/n/q/all] before publishing each tag",
    )
    parser.add_argument(
        "--file",
        type=str,
        default=None,
        help="Path to CHANGELOG.md (defaults to project root / CHANGELOG.md)",
    )
    parser.add_argument(
        "--target",
        type=str,
        default=None,
        help="Target branch or commit SHA for the release (defaults to current checked-out branch)",
    )

    args = parser.parse_args(cli_args)
    root_dir = get_project_root()
    resolved_target = args.target or get_current_branch(root_dir)
    changelog_path = Path(args.file) if args.file else (root_dir / "CHANGELOG.md")

    if not changelog_path.exists():
        print(f"Error: Changelog file not found at '{changelog_path.resolve()}'")
        return 1

    existing_tags = get_existing_git_tags(root_dir)
    releases = parse_changelog(changelog_path)

    if not releases:
        print(f"Error: No releases could be parsed from {changelog_path.name}.")
        return 1

    def resolve_is_prerelease(ver: str) -> bool:
        if args.prerelease_override is not None:
            return bool(args.prerelease_override)
        return is_prerelease_version(ver)

    # 1. Preview Single / Latest Version
    if args.preview is not None or (args.latest and not args.run and not args.preview_all):
        if args.preview in (None, "LATEST") or args.latest:
            entry = releases[0]
            print(f"[*] Previewing latest version in changelog: v{entry['version'].lstrip('v')}")
        else:
            target_version = args.preview.lstrip("v")
            entry = next((r for r in releases if r["version"].lstrip("v") == target_version), None)
            if not entry:
                print(f"Version '{args.preview}' not found in {changelog_path.name}.")
                return 1

        tag = (
            resolve_git_tag(entry["version"], existing_tags)
            or f"v{entry['version'].lstrip('v')} (TAG NOT IN GIT)"
        )
        title = f"Release - v{entry['version'].lstrip('v')}"
        print_release_preview(
            tag,
            title,
            entry["body"],
            1,
            1,
            is_prerelease=resolve_is_prerelease(entry["version"]),
            target=resolved_target,
        )
        return 0

    # 2. Preview All
    if args.preview_all:
        for idx, rel in enumerate(releases, 1):
            tag = (
                resolve_git_tag(rel["version"], existing_tags)
                or f"v{rel['version'].lstrip('v')} (TAG NOT IN GIT)"
            )
            title = f"Release - v{rel['version'].lstrip('v')}"
            print_release_preview(
                tag,
                title,
                rel["body"],
                idx,
                len(releases),
                is_prerelease=resolve_is_prerelease(rel["version"]),
            )
        return 0

    # 3. Handle --latest for publishing
    if args.latest:
        latest_entry = releases[0]
        print(f"[*] Selected latest version in changelog: v{latest_entry['version'].lstrip('v')}")
        releases = [latest_entry]

    # 4. Handle --single for publishing
    elif args.single:
        target = args.single.lstrip("v")
        releases = [r for r in releases if r["version"].lstrip("v") == target]
        if not releases:
            print(f"Version '{args.single}' not found in {changelog_path.name}.")
            return 1

    # Match targets against local git tags
    valid_releases = []
    for rel in releases:
        tag = resolve_git_tag(rel["version"], existing_tags)
        if tag:
            valid_releases.append((tag, rel))
        else:
            print(f"[!] Warning: Git tag for version '{rel['version']}' not found. Skipping.")

    total_valid = len(valid_releases)
    if total_valid == 0:
        print("No matching git tags found to release.")
        return 0

    # Dry-Run Summary
    if not args.run:
        print(f"\n[DRY RUN] Found {total_valid} release(s) ready in {changelog_path.name}:")
        for idx, (tag, rel) in enumerate(valid_releases, 1):
            is_pre = resolve_is_prerelease(tag)
            kind = "PRERELEASE" if is_pre else "STABLE    "
            title = f"Release - v{rel['version'].lstrip('v')}"
            first_line = rel["body"].splitlines()[0] if rel["body"] else ""
            print(
                f"[{idx:02d}/{total_valid:02d}] [{kind}] Tag: {tag:<18} | Title: {title:<26} | {first_line[:36]}..."
            )
        print("\nPass '--run' to publish. Combine with '--draft' to test as draft on GitHub.")
        return 0

    # Publish Execution
    overall_rc = 0
    for idx, (tag, rel) in enumerate(valid_releases, 1):
        is_pre = resolve_is_prerelease(tag)
        title = f"Release - v{rel['version'].lstrip('v')}"
        body = rel["body"]

        if args.interactive:
            print_release_preview(
                tag,
                title,
                body,
                idx,
                total_valid,
                is_prerelease=is_pre,
                target=resolved_target,
            )
            choice = input(f"Publish release for tag '{tag}'? [y/n/q/all]: ").strip().lower()
            if choice == "q":
                break
            elif choice == "n":
                continue
            elif choice == "all":
                args.interactive = False

        kind_desc = "prerelease" if is_pre else "stable release"
        target_label = f", Target '{resolved_target}'" if resolved_target else ""
        print(
            f"Publishing {kind_desc} [{idx}/{total_valid}] -> Tag '{tag}', Title '{title}'{target_label}..."
        )
        rc = publish_release(
            root_dir,
            tag,
            title,
            body,
            is_draft=args.draft,
            is_prerelease=is_pre,
            target=resolved_target,
        )
        if rc != 0:
            overall_rc = rc

    return overall_rc


if __name__ == "__main__":
    sys.exit(run_release_cli())
