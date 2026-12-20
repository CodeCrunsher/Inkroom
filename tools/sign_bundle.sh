#!/bin/sh
set -eu
: "${INKROOM_KEYSTORE:?Set the private keystore path}"
: "${INKROOM_ALIAS:?Set the upload alias}"
: "${INKROOM_STORE_PASSWORD:?Set the store password}"
: "${INKROOM_KEY_PASSWORD:?Set the key password}"
[ "$#" -eq 2 ] && [ -f "$1" ] && [ ! -e "$2" ] || { echo 'Expected unsigned input and a new output path' >&2; exit 1; }
jarsigner -keystore "$INKROOM_KEYSTORE" -storepass:env INKROOM_STORE_PASSWORD -keypass:env INKROOM_KEY_PASSWORD -signedjar "$2" "$1" "$INKROOM_ALIAS"
jarsigner -verify "$2"
