import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 5,
  duration: '20s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

const BASE_URL = __ENV.NYXOS_BASE_URL;

export default function () {
  const jwksRes = http.get(`${BASE_URL}/.well-known/jwks.json`);
  check(jwksRes, { 'JWKS status is 200': (r) => r.status === 200 });

  const typesRes = http.get(`${BASE_URL}/api/v1/events/nyxos-opening-night/ticket-types`);
  check(typesRes, { 'Ticket types status is 200': (r) => r.status === 200 });

  sleep(1);
}