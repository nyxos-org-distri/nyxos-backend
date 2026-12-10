import http from 'k6/http';
import { check } from 'k6';

/**
 * NyxOS QA Breakpoint / Stress Test (>= 100,000 total HTTP requests).
 * Goal: Trigger Kubernetes HPA + AWS Auto Scaling Group and identify the exact
 * throughput (RPS) and failure mode where the QA environment breaks.
 *
 * Planned volume (~111,000 requests in 150 seconds):
 *   Stage 1 (30s): ramp   0 ->  400 RPS (~ 6,000 req)
 *   Stage 2 (30s): ramp 400 ->  800 RPS (~18,000 req)
 *   Stage 3 (45s): hold 800 -> 1000 RPS (~40,500 req)
 *   Stage 4 (45s): ramp 1000 -> 1200 RPS (~49,500 req)
 */
export const options = {
  scenarios: {
    stress_100k: {
      executor: 'ramping-arrival-rate',
      startRate: 100,
      timeUnit: '1s',
      preAllocatedVUs: 150,
      maxVUs: 800,
      stages: [
        { duration: '30s', target: 400 },
        { duration: '30s', target: 800 },
        { duration: '45s', target: 1000 },
        { duration: '45s', target: 1200 },
      ],
    },
  },
  thresholds: {
    // Non-aborting thresholds so the full 100K+ volume completes and reports the breaking point
    http_req_duration: [{ threshold: 'p(95)<2000', abortOnFail: false }],
    http_req_failed: [{ threshold: 'rate<0.10', abortOnFail: false }],
  },
};

const ENDPOINTS = [
  '/.well-known/jwks.json',
  '/api/v1/events/nyxos-opening-night/ticket-types',
];

export default function () {
  const baseUrl = __ENV.NYXOS_BASE_URL;
  if (!baseUrl) {
    throw new Error('NYXOS_BASE_URL environment variable is required');
  }

  const path = ENDPOINTS[__ITER % ENDPOINTS.length];
  const response = http.get(`${baseUrl}${path}`, {
    tags: { endpoint: path },
    timeout: '10s',
  });

  check(response, {
    'status is 200': (r) => r.status === 200,
    'not rate-limited (429)': (r) => r.status !== 429,
    'no server error (5xx)': (r) => r.status < 500,
  });
}

export function handleSummary(data) {
  const reqs = data.metrics.http_reqs ? data.metrics.http_reqs.values.count : 0;
  const rps = data.metrics.http_reqs ? data.metrics.http_reqs.values.rate.toFixed(2) : '0';
  const failRate = data.metrics.http_req_failed
    ? (data.metrics.http_req_failed.values.rate * 100).toFixed(2)
    : '0.00';
  const p95 = data.metrics.http_req_duration
    ? data.metrics.http_req_duration.values['p(95)'].toFixed(1)
    : '0';
  const p99 = data.metrics.http_req_duration
    ? data.metrics.http_req_duration.values['p(99)'].toFixed(1)
    : '0';

  const summaryMd = [
    '## NyxOS QA 100K+ Stress / Breakpoint Report',
    '',
    '| Metric | Observed Value |',
    '| :--- | :--- |',
    `| Target Base URL | \`${__ENV.NYXOS_BASE_URL || 'N/A'}\` |`,
    `| Total Requests Executed | **${reqs.toLocaleString()}** |`,
    `| Average Throughput | **${rps} req/s** |`,
    `| Error Rate (4xx/5xx/timeouts) | **${failRate}%** |`,
    `| Latency p95 | **${p95} ms** |`,
    `| Latency p99 | **${p99} ms** |`,
    '',
    reqs >= 100000
      ? '> Requirement met: >= 100,000 requests executed against QA API Gateway.'
      : '> Warning: Less than 100,000 requests completed (likely due to early saturation or runner CPU limits).',
    '',
  ].join('\n');

  return {
    stdout: `${summaryMd}\n`,
    'k6-stress-100k-summary.md': summaryMd,
    'k6-stress-100k-summary.json': JSON.stringify(data, null, 2),
  };
}