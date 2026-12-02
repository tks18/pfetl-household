module.exports = {
  'tag-prefix': 'v',
  types: [
    {
      type: 'chore',
      section: 'Others 🔧',
      hidden: false,
    },
    {
      type: 'revert',
      section: 'Reverts ◀',
      hidden: false,
    },
    {
      type: 'feat',
      section: 'Features 🔥',
      hidden: false,
    },
    {
      type: 'fix',
      section: 'Bug Fixes 🛠',
      hidden: false,
    },
    {
      type: 'improvement',
      section: 'Feature Improvements 🛠',
      hidden: false,
    },
    {
      type: 'docs',
      section: 'Docs 📃',
      hidden: false,
    },
    {
      type: 'style',
      section: 'Styling 🎨',
      hidden: false,
    },
    {
      type: 'refactor',
      section: 'Code Refactoring 🖌',
      hidden: false,
    },
    {
      type: 'perf',
      section: 'Performance Improvements 🏎',
      hidden: false,
    },
    {
      type: 'test',
      section: 'Tests 🧪',
      hidden: false,
    },
    {
      type: 'build',
      section: 'Build System 🏗',
      hidden: false,
    },
    {
      type: 'ci',
      section: 'CI 🛠',
      hidden: false,
    },
  ],
  bumpFiles: [
    {
      filename: 'package.json',
      type: 'json',
    },
    {
      filename: 'gradle.properties',
      updater: './scripts/gradle-version-updater.js',
    },
  ],
  scripts: {
    postbump:
      'node -e "const fs = require(\'node:fs\'); const pkg = JSON.parse(fs.readFileSync(\'package.json\', \'utf8\')); const props = fs.readFileSync(\'gradle.properties\', \'utf8\'); const nameMatch = props.match(/^VERSION_NAME=([^\\r\\n]+)$/m); const codeMatch = props.match(/^VERSION_CODE=(\\d+)$/m); if (!nameMatch || nameMatch[1].trim() !== pkg.version) { throw new Error(\'Version mismatch between package.json and gradle.properties\'); } if (!codeMatch || Number(codeMatch[1]) < 1) { throw new Error(\'Invalid VERSION_CODE in gradle.properties\'); }" && git add package.json gradle.properties',
  },
};
