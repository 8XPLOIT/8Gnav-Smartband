#!/usr/bin/env bash
set -euo pipefail

ALIAS="${KEY_ALIAS:-band9pronav}"
STOREPASS="${KEYSTORE_PASSWORD:-}"
KEYPASS="${KEY_PASSWORD:-}"

if [[ -z "$STOREPASS" ]]; then
  read -r -s -p "Masukkan KEYSTORE_PASSWORD baru: " STOREPASS
  echo
fi
if [[ -z "$KEYPASS" ]]; then
  KEYPASS="$STOREPASS"
fi

OUT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SIGN_DIR="$OUT_DIR/watch-app/sign"
mkdir -p "$SIGN_DIR"

rm -f "$OUT_DIR/release.jks" "$OUT_DIR/release.p12" "$OUT_DIR/release.pem"

keytool -genkeypair   -v   -keystore "$OUT_DIR/release.jks"   -storetype JKS   -alias "$ALIAS"   -keyalg RSA   -keysize 2048   -validity 10000   -storepass "$STOREPASS"   -keypass "$KEYPASS"   -dname "CN=Band9ProNav, OU=Mobile, O=Local, L=Praya, ST=NTB, C=ID"

keytool -importkeystore   -srckeystore "$OUT_DIR/release.jks"   -destkeystore "$OUT_DIR/release.p12"   -srcstoretype JKS   -deststoretype PKCS12   -srcstorepass "$STOREPASS"   -deststorepass "$STOREPASS"   -srcalias "$ALIAS"

openssl pkcs12 -in "$OUT_DIR/release.p12" -clcerts -nokeys -passin "pass:$STOREPASS"   | openssl x509 -out "$SIGN_DIR/certificate.pem"

openssl pkcs12 -in "$OUT_DIR/release.p12" -nocerts -nodes -passin "pass:$STOREPASS"   | openssl pkcs8 -topk8 -nocrypt -out "$SIGN_DIR/private.pem"

rm -f "$OUT_DIR/release.p12"

echo "Kunci berhasil dibuat:"
echo "  Android: release.jks (simpan sebagai secret SIGNING_JKS_BASE64)"
echo "  Vela:    watch-app/sign/certificate.pem (VELA_CERT_PEM)"
echo "  Vela:    watch-app/sign/private.pem (VELA_PRIVATE_PEM)"
echo "  Alias:   $ALIAS"
echo "Jangan commit file .jks atau private.pem ke GitHub."
