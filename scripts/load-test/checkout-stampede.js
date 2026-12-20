import http from "k6/http";
import { SharedArray } from "k6/data";
import { check } from "k6";
import { Counter } from "k6/metrics";

const ordersCreated = new Counter("orders_created");
const stockRejected = new Counter("stock_rejected");
const server5xxErrors = new Counter("server_5xx_errors");
const unexpectedErrors = new Counter("unexpected_errors");

const BASE_URL = (__ENV.BASE_URL || "http://host.docker.internal:8080").replace(/\/$/, "");
const TOKENS_FILE = __ENV.STAMPEDE_TOKENS_FILE || "/scripts/tmp-stampede-tokens.json";
const PICKUP_BRANCH_ID = __ENV.STAMPEDE_BRANCH_ID;
const EXPECTED_TOTAL = Number(__ENV.STAMPEDE_EXPECTED_TOTAL || "0");
const TARGET_STOCK = Number(__ENV.STAMPEDE_TARGET_STOCK || "5");

const buyers = new SharedArray("buyers", function () {
  return JSON.parse(open(TOKENS_FILE));
});

export const options = {
  scenarios: {
    flash_sale_stampede: {
      executor: "per-vu-iterations",
      vus: 100,
      iterations: 1,
      maxDuration: "60s",
    },
  },
  thresholds: {
    orders_created: [`count==${TARGET_STOCK}`],
    server_5xx_errors: ["count==0"],
    unexpected_errors: ["count==0"],
  },
};

export default function () {
  const buyer = buyers[__VU - 1];
  const idempotencyKey = `stampede-${__VU}-${Date.now()}`;
  const payload = JSON.stringify({
    fulfillmentType: "STORE_PICKUP",
    pickupBranchId: PICKUP_BRANCH_ID,
    paymentMethod: "COD",
    expectedGrandTotal: EXPECTED_TOTAL,
    notes: "Phase 13 k6 last-unit stampede test",
    clientPlatform: "WEB",
  });

  const res = http.post(`${BASE_URL}/api/v1/orders/checkout?locale=en`, payload, {
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${buyer.accessToken}`,
      "Idempotency-Key": idempotencyKey,
    },
    timeout: "30s",
  });

  if (res.status === 201) {
    ordersCreated.add(1);
    check(res, { "order created 201": (r) => r.status === 201 });
  } else if (res.status === 409 || res.status === 400) {
    stockRejected.add(1);
  } else if (res.status >= 500) {
    server5xxErrors.add(1);
    console.error(`5xx VU=${__VU} status=${res.status} body=${res.body}`);
  } else {
    unexpectedErrors.add(1);
    console.error(`Unexpected VU=${__VU} status=${res.status} body=${res.body}`);
  }
}
