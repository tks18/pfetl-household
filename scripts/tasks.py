# pylint: skip-file
import os
import shutil
import subprocess
import sys
from pathlib import Path

from scripts.create_pr import get_project_root
from scripts.create_pr import main as create_pr_main
from scripts.create_releases import (
    get_current_branch,
    is_prerelease_version,
    parse_changelog,
    run_release_cli,
)

ANDROID_APP_ID = "io.github.tks18.pfetl.household"
ANDROID_MAIN_ACTIVITY = "io.github.tks18.pfetl.household.android.MainActivity"


def _gradle_wrapper(root_dir: Path) -> str:
    bat = root_dir / "gradlew.bat"
    if sys.platform == "win32" and bat.exists():
        return str(bat)
    return str(root_dir / "gradlew")


def _run_gradle(*tasks: str) -> int:
    root_dir = get_project_root()
    extra_args = sys.argv[1:]
    cmd = [_gradle_wrapper(root_dir), *tasks, "--console=plain", *extra_args]
    return subprocess.call(cmd, cwd=root_dir)


def _find_adb(root_dir: Path) -> str:
    on_path = shutil.which("adb")
    if on_path:
        return on_path

    exe_name = "adb.exe" if sys.platform == "win32" else "adb"
    for env_var in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        sdk_env = os.environ.get(env_var)
        if sdk_env:
            candidate = Path(sdk_env) / "platform-tools" / exe_name
            if candidate.exists():
                return str(candidate)

    local_props = root_dir / "local.properties"
    if local_props.exists():
        for raw_line in local_props.read_text(encoding="utf-8").splitlines():
            line = raw_line.strip()
            if line.startswith("sdk.dir="):
                raw_dir = line.split("=", 1)[1].strip()
                # Unescape Java properties path separators (e.g. C\:\\Users\\...)
                sdk_path = raw_dir.replace("\\\\", "\\").replace("\\:", ":")
                candidate = Path(sdk_path) / "platform-tools" / exe_name
                if candidate.exists():
                    return str(candidate)

    return exe_name


def gradle_tasks(*tasks: str):
    """Run arbitrary Gradle tasks forwarded from Yarn scripts."""
    sys.exit(_run_gradle(*tasks))


def lint():
    """Run ktlintCheck across all Gradle modules."""
    sys.exit(
        _run_gradle(
            ":shared:ktlintCheck",
            ":androidApp:ktlintCheck",
            ":desktopApp:ktlintCheck",
            ":benchmark:ktlintCheck",
        )
    )


def lint_fix():
    """Run ktlintFormat across all Gradle modules."""
    sys.exit(
        _run_gradle(
            ":shared:ktlintFormat",
            ":androidApp:ktlintFormat",
            ":desktopApp:ktlintFormat",
            ":benchmark:ktlintFormat",
        )
    )


def verify_fast():
    """Run Gradle verifyFast (ktlint checks, shared/desktop/android unit tests, debug & desktop builds)."""
    sys.exit(_run_gradle("verifyFast"))


def verify_full():
    """Run Gradle verifyFast + verifyFull gates."""
    sys.exit(_run_gradle("verifyFast", "verifyFull"))


def verify_visual():
    """Run Gradle verifyVisual gate."""
    sys.exit(_run_gradle("verifyVisual"))


def verify_perf():
    """Run Gradle verifyPerformance gate."""
    sys.exit(_run_gradle("verifyPerformance"))


def verify_all():
    """Run all Gradle verification gates (fast, full, visual, performance)."""
    sys.exit(
        _run_gradle("verifyFast", "verifyFull", "verifyVisual", "verifyPerformance")
    )


def test_all():
    """Run all JVM and Android host unit test suites."""
    sys.exit(
        _run_gradle(
            ":shared:jvmTest",
            ":shared:testAndroidHostTest",
            ":androidApp:testDebugUnitTest",
            ":desktopApp:jvmTest",
        )
    )


def android_run():
    """Install debug APK on connected Android device/emulator and launch MainActivity."""
    root_dir = get_project_root()
    install_code = _run_gradle(":androidApp:installDebug")
    if install_code != 0:
        sys.exit(install_code)

    adb_bin = _find_adb(root_dir)
    component = f"{ANDROID_APP_ID}/{ANDROID_MAIN_ACTIVITY}"
    launch_code = subprocess.call(
        [adb_bin, "shell", "am", "start", "-W", "-n", component],
        cwd=root_dir,
    )
    sys.exit(launch_code)


def android_logcat():
    """Stream Android logcat filtered to the running app PID (or full device log if not running)."""
    root_dir = get_project_root()
    adb_bin = _find_adb(root_dir)
    pid_proc = subprocess.run(
        [adb_bin, "shell", "pidof", "-s", ANDROID_APP_ID],
        cwd=root_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    pid = pid_proc.stdout.strip()
    cmd = [adb_bin, "logcat", "-v", "time"]
    if pid:
        cmd.append(f"--pid={pid}")
    sys.exit(subprocess.call(cmd, cwd=root_dir))


def desktop_run():
    """Run the Compose Desktop companion app."""
    sys.exit(_run_gradle(":desktopApp:run"))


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
    sys.argv = [
        sys.argv[0],
        "--map",
        ".commit_overrides.json",
        "--dry-run",
    ] + passed_args
    sys.exit(auto_commit_main())


def commit_overrides_only():
    """Execute commits ONLY for files explicitly listed in .commit_overrides.json."""
    from scripts.auto_commit import main as auto_commit_main

    passed_args = sys.argv[1:]
    sys.argv = [
        sys.argv[0],
        "--map",
        ".commit_overrides.json",
        "--only-mapped",
        "--run",
    ] + passed_args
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


def release_pipeline(with_pr: bool = True, draft: bool = False):
    """Execute post-tag release pipeline: git push -> create/update PR -> GitHub release."""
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
    head_branch = get_current_branch(root_dir) or "dev"
    base_branch = "master"

    console.print(
        "\n[bold cyan]═════ Starting Automated Post-Release Pipeline ═════[/bold cyan]\n"
    )

    # Step 1: Git Push with follow-tags to origin <head_branch>
    console.print(
        f"[bold yellow]Step 1: Pushing commits and release tags to origin {head_branch}...[/bold yellow]"
    )
    push_proc = subprocess.run(
        ["git", "push", "--follow-tags", "origin", head_branch],
        cwd=root_dir,
        check=False,
    )
    if push_proc.returncode != 0:
        console.print("[bold red]Pipeline aborted: git push failed.[/bold red]")
        sys.exit(push_proc.returncode)

    pipeline_rc = 0

    # Step 2: Create/update PR from <head_branch> into master (idempotent for prereleases and milestones)
    if with_pr:
        if head_branch == base_branch:
            console.print(
                f"\n[yellow]Step 2: Skipping PR because active branch is already '{base_branch}'.[/yellow]"
            )
        else:
            console.print(
                f"\n[bold yellow]Step 2: Creating/updating Pull Request '{head_branch}' -> '{base_branch}'...[/bold yellow]"
            )
            pr_code = create_pr_main(["--run", "--head", head_branch, "--base", base_branch])
            if pr_code != 0:
                console.print(
                    "[bold red]Pipeline error: PR creation/update failed.[/bold red]"
                )
                pipeline_rc = pr_code

    # Step 3: Create or publish GitHub Release targeting the pushed branch so tag commit resolves cleanly
    if is_pre:
        step_label = "GitHub Draft Prerelease" if draft else "GitHub Prerelease"
    else:
        step_label = "GitHub Draft Release" if draft else "GitHub Release"
    console.print(
        f"\n[bold yellow]Step 3: Publishing {step_label} for latest version (target: {head_branch})...[/bold yellow]"
    )
    rel_flags = ["--latest", "--run", "--target", head_branch]
    if draft:
        rel_flags.append("--draft")
    rel_code = run_release_cli(rel_flags)
    if rel_code != 0:
        console.print(
            "[bold red]Pipeline error: Release creation failed.[/bold red]"
        )
        pipeline_rc = rel_code

    if pipeline_rc != 0:
        console.print(
            "\n[bold red]═════ Automated Post-Release Pipeline Finished With Errors ═════[/bold red]\n"
        )
        sys.exit(pipeline_rc)

    console.print(
        "\n[bold green]═════ Automated Post-Release Pipeline Completed ═════[/bold green]\n"
    )
    sys.exit(0)
