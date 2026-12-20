import http from "k6/http";
import { check, sleep } from "k6";
import { Counter, Rate } from "k6/metrics";

const server5xxErrors = new Counter("server_5xx_errors");
const requestSuccessRate = new Rate("request_success_rate");

const BASE_URL = (__ENV.BASE_URL || "http://host.docker.internal:8080").replace(/\/$/, "");
const PRODUCT_SLUG = __ENV.PRODUCT_SLUG || "samsung-galaxy-s26-ultra";

export const options = {
  stages: [
    { duration: "5s", target: 15 },
    { duration: "15s", target: 50 },
    { duration: "5s", target: 0 },
  ],
  thresholds: {
    http_req_failed: ["rate<0.01"],
    server_5xx_errors: ["count==0"],
    http_req_duration: ["p(95)<500"],
    request_success_rate: ["rate>0.99"],
  },
};

export default function () {
  const responses = http.batch([
    ["GET", `${BASE_URL}/api/v1/homepage?locale=en`],
    ["GET", `${BASE_URL}/api/v1/search?q=samsung&locale=en`],
    ["GET", `${BASE_URL}/api/v1/products/${encodeURIComponent(PRODUCT_SLUG)}?locale=en`],
  ]);

  for (const res of responses) {
    if (res.status >= 500) {
      server5xxErrors.add(1);
    }
    const ok = check(res, {
      "status is 200": (r) => r.status === 200,
    });
    requestSuccessRate.add(ok);
  }

  sleep(0.2);
}
