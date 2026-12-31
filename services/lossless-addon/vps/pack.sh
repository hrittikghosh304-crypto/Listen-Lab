#!/usr/bin/env bash
# Builds listenlab-addon-vps.tar.gz: everything the VPS needs, in one folder.
#   bash services/lossless-addon/vps/pack.sh [output directory]
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC="$(dirname "$HERE")"
OUT="${1:-$PWD}"
STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
mkdir "$STAGE/listenlab-addon"
cp "$SRC"/server.mjs "$SRC"/worker.mjs "$SRC"/cache.mjs "$SRC"/pool.mjs "$SRC"/usage-server.mjs "$SRC"/auth.mjs "$SRC"/security.mjs "$SRC"/attestation.mjs "$SRC"/control.mjs "$SRC"/control.html "$SRC"/control.js "$SRC"/control.css "$STAGE/listenlab-addon/"
mkdir -p "$OUT" "$STAGE/listenlab-addon/usage-api/dashboard"
USAGE="$SRC/../../usage-api"
cp "$USAGE"/worker.mjs "$USAGE"/auth.mjs "$USAGE"/addons.mjs "$USAGE"/schema.sql "$STAGE/listenlab-addon/usage-api/"
cp "$USAGE"/dashboard/index.html "$USAGE"/dashboard/dashboard.js "$USAGE"/dashboard/dashboard.css "$USAGE"/dashboard/model.mjs "$USAGE"/dashboard/session.mjs "$STAGE/listenlab-addon/usage-api/dashboard/"
cp "$HERE"/import-usage.mjs "$STAGE/listenlab-addon/"
cp "$HERE"/install.sh "$HERE"/listenlab-addon.env "$HERE"/README.md "$STAGE/listenlab-addon/"
tar -czf "$OUT/listenlab-addon-vps.tar.gz" -C "$STAGE" listenlab-addon
echo "$OUT/listenlab-addon-vps.tar.gz"

python3 - "$STAGE" "$OUT" <<'PYZIP'
import pathlib,sys,zipfile,hashlib
stage,out=map(pathlib.Path,sys.argv[1:])
archive=out/'listenlab-hostinger.zip'
with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED) as z:
 for f in sorted((stage/'listenlab-addon').rglob('*')):
  if f.is_file(): z.write(f,f.relative_to(stage))
(out/'listenlab-hostinger.zip.sha256').write_text(hashlib.sha256(archive.read_bytes()).hexdigest()+'  '+archive.name+'\n')
print(archive)
PYZIP
