#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${NYXOS_BASE_URL:?NYXOS_BASE_URL must be set}"
RAND=$((RANDOM % 90000 + 10000))
EMAIL="qa.e2e.${RAND}@nyxos.io"
PASS="NyxosQaPass2026!"
IDEM_KEY="qa-e2e-order-${RAND}"

echo "=== Running NyxOS QA Functional Tests against ${BASE_URL} ==="

echo "[1/7] Checking JWKS public key endpoint..."
JWKS=$(curl -sf "${BASE_URL}/.well-known/jwks.json")
echo "$JWKS" | jq -e '.keys[0].alg == "RS256"' >/dev/null
echo "  PASS: RS256 JWKS available"

echo "[2/7] Registering user in Active Directory + RDS PostgreSQL..."
REG_STATUS=$(curl -s -o /tmp/reg.json -w "%{http_code}" -X POST "${BASE_URL}/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${EMAIL}\",\"displayName\":\"QA E2E User\",\"password\":\"${PASS}\"}")
test "$REG_STATUS" -eq 201
echo "  PASS: User registered (${EMAIL})"

echo "[3/7] Verifying duplicate registration is rejected (409 Conflict)..."
DUP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" -X POST "${BASE_URL}/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${EMAIL}\",\"displayName\":\"QA E2E User\",\"password\":\"${PASS}\"}")
test "$DUP_STATUS" -eq 409
echo "  PASS: Duplicate email rejected with 409"

echo "[4/7] Authenticating against Active Directory and verifying /api/v1/users/me..."
LOGIN=$(curl -sf -X POST "${BASE_URL}/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${EMAIL}\",\"password\":\"${PASS}\"}")
TOKEN=$(echo "$LOGIN" | jq -r '.accessToken')
test -n "$TOKEN" -a "$TOKEN" != "null"

ME=$(curl -sf "${BASE_URL}/api/v1/users/me" -H "Authorization: Bearer ${TOKEN}")
echo "$ME" | jq -e ".email == \"${EMAIL}\"" >/dev/null
echo "  PASS: JWT RS256 issued and validated"

echo "[5/7] Listing ticket types for nyxos-opening-night..."
TYPES=$(curl -sf "${BASE_URL}/api/v1/events/nyxos-opening-night/ticket-types")
echo "$TYPES" | jq -e 'length >= 2' >/dev/null
echo "  PASS: Ticket types retrieved"

echo "[6/7] Purchasing VIP ticket + verifying Idempotency-Key replay..."
ORDER1=$(curl -sf -X POST "${BASE_URL}/api/v1/orders" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Idempotency-Key: ${IDEM_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"ticketTypeId":"11111111-1111-1111-1111-111111111102","quantity":1}')
ORDER1_ID=$(echo "$ORDER1" | jq -r '.orderId')
TICKET_ID=$(echo "$ORDER1" | jq -r '.tickets[0].ticketId')

ORDER2=$(curl -sf -X POST "${BASE_URL}/api/v1/orders" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Idempotency-Key: ${IDEM_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"ticketTypeId":"11111111-1111-1111-1111-111111111102","quantity":1}')
ORDER2_ID=$(echo "$ORDER2" | jq -r '.orderId')
test "$ORDER1_ID" = "$ORDER2_ID"
echo "  PASS: Ticket issued (${TICKET_ID}) and idempotent replay returned same orderId"

echo "[7/7] Reading CQRS projection from DynamoDB and cancelling ticket..."
MY_TICKETS=$(curl -sf "${BASE_URL}/api/v1/tickets/me" -H "Authorization: Bearer ${TOKEN}")
echo "$MY_TICKETS" | jq -e ".[] | select(.ticketId == \"${TICKET_ID}\" and .status == \"ISSUED\")" >/dev/null

CANCEL=$(curl -sf -X POST "${BASE_URL}/api/v1/tickets/${TICKET_ID}/cancel" \
  -H "Authorization: Bearer ${TOKEN}")
echo "$CANCEL" | jq -e '.status == "CANCELLED"' >/dev/null
echo "  PASS: DynamoDB CQRS read model verified and ticket cancelled"

echo "=== ALL 7 QA FUNCTIONAL E2E TESTS PASSED ==="