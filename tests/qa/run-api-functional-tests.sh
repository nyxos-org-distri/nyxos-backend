#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${NYXOS_BASE_URL:?NYXOS_BASE_URL must be set}"
echo "=== [FUNCTIONAL TESTS] Target: ${BASE_URL} ==="

echo "[1/4] Verify JWKS RS256 public key contract..."
curl -sf "${BASE_URL}/.well-known/jwks.json" | jq -e '.keys[0].alg == "RS256" and .keys[0].kty == "RSA"' >/dev/null

echo "[2/4] Verify public ticket catalog returns valid JSON array..."
curl -sf "${BASE_URL}/api/v1/events/nyxos-opening-night/ticket-types" | jq -e 'length >= 2' >/dev/null

echo "[3/4] Verify protected /api/v1/users/me rejects unauthenticated requests (401/403)..."
UNAUTH_CODE=$(curl -s -o /dev/null -w "%{http_code}" "${BASE_URL}/api/v1/users/me")
test "$UNAUTH_CODE" -eq 401 -o "$UNAUTH_CODE" -eq 403

echo "[4/4] Verify Web Frontend root serves HTML (200 OK)..."
WEB_CODE=$(curl -s -o /tmp/index.html -w "%{http_code}" "${BASE_URL}/")
test "$WEB_CODE" -eq 200
grep -qi "NyxOS" /tmp/index.html

echo "=== ALL FUNCTIONAL TESTS PASSED ==="