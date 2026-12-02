# pylint: skip-file
import subprocess
import sys
from pathlib import Path

from scripts.create_pr import get_project_root, main as create_pr_main
from scripts.create_releases import is_prerelease_version, parse_changelog, run_release_cli


def _gradle_wrapper(root_dir: Path) -> str:
    bat = root_dir / "gradlew.bat"
    if sys.platform == "win32" and bat.exists():
        return str(bat)
    return str(root_dir / "gradlew")


def verify_fast():
    """Run Gradle verifyFast (ktlint checks, shared/desktop/android unit tests, debug & desktop builds)."""
    root_dir = get_project_root()
    sys.exit(subprocess.call([_gradle_wrapper(root_dir), "verifyFast", "--console=plain"], cwd=root_dir))


def verify_full():
    """Run Gradle verifyFast + verifyFull gates."""
    root_dir = get_project_root()
    sys.exit(
        subprocess.call(
            [_gradle_wrapper(root_dir), "verifyFast", "verifyFull", "--console=plain"],
            cwd=root_dir,
        )
    )


def release_preview():
    """Preview release notes for the latest version in CHANGELOG.md."""
    sys.exit(run_release_cli(["--preview"]))


def release_preview_all():
    """Preview full release notes for all versions in CHANGELOG.md."""
    sys.exit(run_release_cli(["--preview-all"]))


def release_dry_run():
    """List matching Git tags and changelog entries in dry-run mode."""
    sys.exit(run_release_cli([]))


def release_latest():
    """Publish the latest changelog version (auto-detecting prerelease vs stable) to GitHub."""
    sys.exit(run_release_cli(["--latest", "--run"]))


def release_latest_draft():
    """Publish the latest changelog version as a draft on GitHub."""
    sys.exit(run_release_cli(["--latest", "--run", "--draft"]))


def release_all():
    """Publish all unreleased historical tags interactively to GitHub."""
    sys.exit(run_release_cli(["--run", "--interactive"]))


def release_all_draft():
    """Publish all unreleased historical tags as drafts to GitHub."""
    sys.exit(run_release_cli(["--run", "--draft"]))


def commit():
    """Run automated conventional commit tool, forwarding any CLI flags."""
    from scripts.auto_commit import main as auto_commit_main

    sys.exit(auto_commit_main())


def commit_preview():
    """Preview automated conventional commits without executing git commands."""
    from scripts.auto_commit import main as auto_commit_main

    sys.argv = [sys.argv[0], "--dry-run"]
    sys.exit(auto_commit_main())


def commit_run():
    """Execute automated conventional commits file-by-file."""
    from scripts.auto_commit import main as auto_commit_main

    sys.argv = [sys.argv[0], "--run"]
    sys.exit(auto_commit_main())


def commit_interactive():
    """Run interactive file-by-file conventional commit wizard."""
    from scripts.auto_commit import main as auto_commit_main

    passed_args = sys.argv[1:]
    if "-i" not in passed_args and "--interactive" not in passed_args:
        passed_args.insert(0, "--interactive")
    sys.argv = [sys.argv[0]] + passed_args
    sys.exit(auto_commit_main())


def commit_overrides():
    """Execute automated conventional commits using .commit_overrides.json directly."""
    from scripts.auto_commit import main as auto_commit_main

    passed_args = sys.argv[1:]
    sys.argv = [sys.argv[0], "--map", ".commit_overrides.json", "--run"] + passed_args
    sys.exit(auto_commit_main())


def commit_overrides_preview():
    """Preview automated conventional commits using .commit_overrides.json without committing."""
    from scripts.auto_commit import main as auto_commit_main

    passed_args = sys.argv[1:]
    sys.argv = [sys.argv[0], "--map", ".commit_overrides.json", "--dry-run"] + passed_args
    sys.exit(auto_commit_main())


def commit_overrides_only():
    """Execute commits ONLY for files explicitly listed in .commit_overrides.json."""
    from scripts.auto_commit import main as auto_commit_main

    passed_args = sys.argv[1:]
    sys.argv = [sys.argv[0], "--map", ".commit_overrides.json", "--only-mapped", "--run"] + passed_args
    sys.exit(auto_commit_main())


def pr_preview():
    """Preview GitHub Pull Request title, changelog body, and Gradle verification summary."""
    passed_args = sys.argv[1:]
    if "--preview" not in passed_args and "--dry-run" not in passed_args:
        passed_args.insert(0, "--preview")
    sys.exit(create_pr_main(passed_args))


def pr_create():
    """Create or update GitHub Pull Request from dev into master."""
    passed_args = sys.argv[1:]
    if "--run" not in passed_args:
        passed_args.insert(0, "--run")
    sys.exit(create_pr_main(passed_args))


def release_pipeline(with_pr: bool | None = None, draft: bool = True):
    """Execute post-tag release pipeline: git push -> (optional PR for milestone releases) -> GitHub release.

    For SemVer prereleases (e.g. v0.1.0-dev.0, v0.1.0-alpha.1, v1.0.0-beta.1), pushes to dev and
    publishes a GitHub `--prerelease` without forcing a dev -> master PR unless `with_pr=True`.
    For milestone/stable releases (e.g. v0.1.0, v1.0.0), opens/updates the dev -> master PR too.
    """
    from rich.console import Console

    console = Console()
    root_dir = get_project_root()
    changelog_path = root_dir / "CHANGELOG.md"
    latest_version = ""
    if changelog_path.exists():
        entries = parse_changelog(changelog_path)
        if entries:
            latest_version = entries[0]["version"]

    is_pre = is_prerelease_version(latest_version) if latest_version else False
    should_open_pr = (not is_pre) if with_pr is None else with_pr

    console.print("\n[bold cyan]═════ Starting Automated Post-Release Pipeline ═════[/bold cyan]\n")

    # Step 1: Git Push with follow-tags to origin dev
    console.print("[bold yellow]Step 1: Pushing commits and release tags to origin dev...[/bold yellow]")
    push_proc = subprocess.run(["git", "push", "--follow-tags", "origin", "dev"], cwd=root_dir, check=False)
    if push_proc.returncode != 0:
        console.print("[bold red]Pipeline aborted: git push failed.[/bold red]")
        sys.exit(push_proc.returncode)

    # Step 2: Create/update PR from dev into master on milestone releases (or if explicitly requested)
    if should_open_pr:
        console.print("\n[bold yellow]Step 2: Creating/updating Pull Request into master...[/bold yellow]")
        pr_code = create_pr_main(["--run", "--head", "dev", "--base", "master"])
        if pr_code != 0:
            console.print("[bold red]Pipeline warning: PR creation had errors.[/bold red]")
    else:
        console.print(
            f"\n[dim]Step 2: Skipping dev -> master PR for prerelease '{latest_version}' "
            "(PR opens automatically when cutting milestone release).[/dim]"
        )

    # Step 3: Create GitHub Release (auto-marks --prerelease when SemVer has a prerelease suffix)
    step_label = "GitHub Draft Prerelease" if (is_pre and draft) else ("GitHub Prerelease" if is_pre else "GitHub Draft Release")
    console.print(f"\n[bold yellow]Step 3: Creating {step_label} for latest version...[/bold yellow]")
    rel_flags = ["--latest", "--run"]
    if draft:
        rel_flags.append("--draft")
    rel_code = run_release_cli(rel_flags)
    if rel_code != 0:
        console.print("[bold red]Pipeline warning: Release creation had errors.[/bold red]")

    console.print("\n[bold green]═════ Automated Post-Release Pipeline Completed ═════[/bold green]\n")
    sys.exit(0)
