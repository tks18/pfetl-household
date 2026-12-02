#!/usr/bin/env node
'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const ROOT_DIR = path.resolve(__dirname, '..');
const PACKAGE_JSON_PATH = path.join(ROOT_DIR, 'package.json');

function readPackageVersion() {
  const pkg = JSON.parse(fs.readFileSync(PACKAGE_JSON_PATH, 'utf8'));
  return String(pkg.version || '0.0.0').trim();
}

function parsePrereleaseInfo(version) {
  const coreAndPre = version.split('+', 1)[0];
  const dashIdx = coreAndPre.indexOf('-');
  const core = dashIdx === -1 ? coreAndPre : coreAndPre.slice(0, dashIdx);
  const prereleasePart = dashIdx === -1 ? null : coreAndPre.slice(dashIdx + 1);

  const [majorStr = '0', minorStr = '0', patchStr = '0'] = core.split('.');
  const major = Number.parseInt(majorStr, 10) || 0;
  const minor = Number.parseInt(minorStr, 10) || 0;
  const patch = Number.parseInt(patchStr, 10) || 0;

  let prereleaseTag = null;
  if (prereleasePart) {
    const firstToken = prereleasePart.split('.')[0];
    if (firstToken && !/^\d+$/.test(firstToken)) {
      prereleaseTag = firstToken;
    }
  }

  let activeType = 'patch';
  if (patch === 0) {
    activeType = minor === 0 && major > 0 ? 'major' : 'minor';
  }

  return {
    isPrerelease: dashIdx !== -1,
    prereleaseTag,
    activeType,
  };
}

function parseCliArgs(argv) {
  let mode = 'default';
  let defaultTag = null;
  let explicitPrerelease = null;
  let explicitReleaseAs = null;
  const passthrough = [];

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--') {
      continue;
    }
    if (arg === '--mode' && i + 1 < argv.length) {
      mode = argv[i + 1];
      i += 1;
      continue;
    }
    if (arg.startsWith('--mode=')) {
      mode = arg.slice('--mode='.length);
      continue;
    }
    if (arg === '--tag' && i + 1 < argv.length) {
      defaultTag = argv[i + 1];
      i += 1;
      continue;
    }
    if (arg.startsWith('--tag=')) {
      defaultTag = arg.slice('--tag='.length);
      continue;
    }
    if (arg === '--prerelease' || arg === '-p') {
      const next = argv[i + 1];
      if (next && !next.startsWith('-')) {
        explicitPrerelease = next;
        i += 1;
      } else {
        explicitPrerelease = '__AUTO__';
      }
      continue;
    }
    if (arg.startsWith('--prerelease=')) {
      explicitPrerelease = arg.slice('--prerelease='.length) || '__AUTO__';
      continue;
    }
    if (arg === '--release-as' || arg === '-r') {
      if (i + 1 < argv.length) {
        explicitReleaseAs = argv[i + 1];
        i += 1;
      }
      continue;
    }
    if (arg.startsWith('--release-as=')) {
      explicitReleaseAs = arg.slice('--release-as='.length);
      continue;
    }
    passthrough.push(arg);
  }

  return {
    mode,
    defaultTag,
    explicitPrerelease,
    explicitReleaseAs,
    passthrough,
  };
}

function resolveStandardVersionCli() {
  const candidates = [
    path.join(ROOT_DIR, 'node_modules', 'standard-version', 'bin', 'cli.js'),
  ];

  if (process.env.APPDATA) {
    candidates.push(
      path.join(process.env.APPDATA, 'npm', 'node_modules', 'standard-version', 'bin', 'cli.js'),
    );
  }
  const nodeDir = path.dirname(process.execPath);
  candidates.push(
    path.join(nodeDir, 'node_modules', 'standard-version', 'bin', 'cli.js'),
    path.join(nodeDir, '..', 'lib', 'node_modules', 'standard-version', 'bin', 'cli.js'),
  );

  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }
  return null;
}

function main() {
  const parsed = parseCliArgs(process.argv.slice(2));
  const currentVersion = readPackageVersion();
  const info = parsePrereleaseInfo(currentVersion);

  const svArgs = ['--commit-all'];

  if (parsed.mode === 'pre' || parsed.explicitPrerelease !== null) {
    const chosenTag =
      parsed.explicitPrerelease && parsed.explicitPrerelease !== '__AUTO__'
        ? parsed.explicitPrerelease
        : parsed.defaultTag || info.prereleaseTag || 'dev';

    // When starting a prerelease from a stable/initial version (e.g. 0.0.0 -> 0.1.0-dev.0
    // or 0.1.0 -> 0.2.0-dev.0), target the next minor milestone unless --release-as is given.
    // When continuing an existing prerelease (e.g. 0.1.0-dev.0 -> 0.1.0-dev.1), pin the active
    // release type so chore/docs/test-only phases never fall back to conventional-recommended-bump null.
    const chosenReleaseAs =
      parsed.explicitReleaseAs || (info.isPrerelease ? info.activeType : 'minor');

    svArgs.push('--release-as', chosenReleaseAs, '--prerelease', chosenTag);
  } else if (parsed.explicitReleaseAs) {
    svArgs.push('--release-as', parsed.explicitReleaseAs);
  }

  svArgs.push(...parsed.passthrough);

  const cliPath = resolveStandardVersionCli();
  const result = cliPath
    ? spawnSync(process.execPath, [cliPath, ...svArgs], {
        cwd: ROOT_DIR,
        stdio: 'inherit',
      })
    : spawnSync('standard-version', svArgs, {
        cwd: ROOT_DIR,
        stdio: 'inherit',
        shell: process.platform === 'win32',
      });

  if (result.error) {
    console.error(`Failed to execute standard-version: ${result.error.message}`);
    process.exit(1);
  }
  process.exit(result.status === null ? 1 : result.status);
}

main();
