module.exports.readVersion = function (contents) {
  const match = contents.match(/^VERSION_NAME=([^\r\n]+)$/m);
  if (!match) return null;
  // Strip development suffix (e.g. 0.1.0-dev -> 0.1.0) so standard-version reads clean SemVer
  return match[1].trim().replace(/-dev$/, '');
};

module.exports.writeVersion = function (contents, version) {
  if (!/^VERSION_NAME=[^\r\n]+$/m.test(contents)) {
    throw new Error('gradle.properties is missing VERSION_NAME');
  }
  if (!/^VERSION_CODE=\d+$/m.test(contents)) {
    throw new Error('gradle.properties is missing numeric VERSION_CODE');
  }

  let updated = contents.replace(
    /^VERSION_NAME=[^\r\n]+$/m,
    `VERSION_NAME=${version}`,
  );
  updated = updated.replace(
    /^VERSION_CODE=(\d+)$/m,
    (_, code) => `VERSION_CODE=${Number.parseInt(code, 10) + 1}`,
  );
  return updated;
};
