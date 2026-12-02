#!/usr/bin/env bash
# Creates MyCloset's release signing key (release.jks) and keystore.properties in the
# project root. Both are git-ignored. Passwords are typed here and never shown.
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -e release.jks ] || [ -e keystore.properties ]; then
  echo "release.jks or keystore.properties already exists; not overwriting." >&2
  exit 1
fi
read -r -p "Name for the certificate (e.g. your full name): " owner
while true; do
  read -r -s -p "Keystore password (6+ characters): " pw; echo
  read -r -s -p "Repeat it: " pw2; echo
  [ "$pw" = "$pw2" ] && [ ${#pw} -ge 6 ] && [[ "$pw" != *\\* ]] && break
  echo "Passwords must match, be 6+ characters, and contain no backslash. Try again."
done
keytool -genkeypair -v -keystore release.jks -alias mycloset -keyalg RSA -keysize 4096 \
  -validity 10000 -dname "CN=${owner}, O=MyCloset" -storepass "$pw" -keypass "$pw" >/dev/null
umask 077
printf 'storeFile=release.jks\nstorePassword=%s\nkeyAlias=mycloset\nkeyPassword=%s\n' "$pw" "$pw" > keystore.properties
chmod 600 release.jks keystore.properties
echo
echo "Done: release.jks and keystore.properties created."
echo "Back up release.jks and the password somewhere safe. Every future update must be signed with this key."
