#!/usr/bin/env bash
# Mengisi Pengaturan aplikasi dari versi CLI lewat adb (build debug saja). Nilai rahasia tidak dicetak.
set -euo pipefail
SRC="${1:-$(cd "$(dirname "$0")/../../vpn-connect" && pwd)}"
PKG=id.fauzi.vpnconnect
[[ -f "$SRC/auto-connect-vpn.sh" && -f "$SRC/client.ovpn" ]] || { echo "Tidak ketemu auto-connect-vpn.sh / client.ovpn di $SRC" >&2; exit 1; }
eval "$(grep -E '^(TOTP_SEED|VPN_USERNAME|VPN_PASSWORD|VPN_REMOTE_HOST|VPN_REMOTE_PORT|VPN_REMOTE_PROTO)=' "$SRC/auto-connect-vpn.sh")"
esc() { printf '%s' "$1" | sed 's/\\/\\\\/g'; }
adb shell run-as "$PKG" mkdir -p files
{
  printf 'username=%s\n' "$(esc "$VPN_USERNAME")"
  printf 'password=%s\n' "$(esc "$VPN_PASSWORD")"
  printf 'totp_seed=%s\n' "$(esc "$TOTP_SEED")"
  printf 'host=%s\n' "$(esc "$VPN_REMOTE_HOST")"
  printf 'port=%s\n' "$(esc "$VPN_REMOTE_PORT")"
  printf 'proto=%s\n' "$(esc "$VPN_REMOTE_PROTO")"
} | adb shell "run-as $PKG sh -c 'cat > files/vpn.properties'"
adb shell "run-as $PKG sh -c 'cat > files/client.ovpn'" < "$SRC/client.ovpn"
adb shell run-as "$PKG" chmod 600 files/vpn.properties files/client.ovpn
echo "Profil terpasang di HP."
