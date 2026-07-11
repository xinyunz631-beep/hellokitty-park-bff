#!/usr/bin/env node
"use strict";

const fs = require("fs");
const http = require("http");
const path = require("path");

const host = process.env.HOST || "127.0.0.1";
const port = Number(process.env.PORT || 18080);
const htmlPath = path.join(__dirname, "pos-mobileapi-simulator.html");

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type,X-Trace-Id",
    "Access-Control-Max-Age": "86400"
  };
}

function sendJson(response, status, payload) {
  response.writeHead(status, {
    ...corsHeaders(),
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store"
  });
  response.end(JSON.stringify(payload, null, 2));
}

function readBody(request) {
  return new Promise((resolve, reject) => {
    let body = "";
    request.setEncoding("utf8");
    request.on("data", (chunk) => {
      body += chunk;
      if (body.length > 1024 * 1024) {
        request.destroy(new Error("request body too large"));
      }
    });
    request.on("end", () => resolve(body));
    request.on("error", reject);
  });
}

function normalizeForm(form) {
  const params = new URLSearchParams();
  Object.entries(form || {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value) !== "") {
      params.append(key, String(value));
    }
  });
  return params;
}

function headersToObject(headers) {
  const result = {};
  headers.forEach((value, key) => {
    result[key] = value;
  });
  return result;
}

function responseCharset(headers) {
  const contentType = String(headers.get("content-type") || "");
  const match = contentType.match(/charset\s*=\s*([^;\s]+)/i);
  return match ? match[1].replace(/["']/g, "") : "utf-8";
}

async function proxyPos(request, response) {
  let payload;
  try {
    payload = JSON.parse(await readBody(request));
  } catch (error) {
    sendJson(response, 400, { error: "INVALID_JSON", message: String(error.message || error) });
    return;
  }

  const targetUrl = String(payload.url || "");
  if (!/^https?:\/\//i.test(targetUrl)) {
    sendJson(response, 400, { error: "INVALID_TARGET_URL", message: "url must start with http:// or https://" });
    return;
  }

  const headers = {
    "Content-Type": "application/x-www-form-urlencoded",
    "User-Agent": "hkp-pos-mobileapi-simulator/1.0"
  };
  if (payload.traceId) {
    headers["X-Trace-Id"] = String(payload.traceId);
  }

  try {
    const startedAt = Date.now();
    const upstream = await fetch(targetUrl, {
      method: "POST",
      headers,
      body: normalizeForm(payload.form).toString()
    });
    const bodyBuffer = await upstream.arrayBuffer();
    const bodyText = new TextDecoder(responseCharset(upstream.headers)).decode(bodyBuffer);
    let bodyJson;
    try {
      bodyJson = JSON.parse(bodyText);
    } catch {
      bodyJson = undefined;
    }
    sendJson(response, 200, {
      proxied: true,
      targetUrl,
      httpStatus: upstream.status,
      elapsedMs: Date.now() - startedAt,
      headers: headersToObject(upstream.headers),
      bodyText,
      bodyJson
    });
  } catch (error) {
    sendJson(response, 502, {
      error: "UPSTREAM_REQUEST_FAILED",
      targetUrl,
      message: String(error.message || error)
    });
  }
}

const server = http.createServer(async (request, response) => {
  if (request.method === "OPTIONS") {
    response.writeHead(204, corsHeaders());
    response.end();
    return;
  }

  if ((request.url === "/" || request.url === "/pos-mobileapi-simulator.html") && request.method === "GET") {
    response.writeHead(200, {
      ...corsHeaders(),
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store"
    });
    fs.createReadStream(htmlPath).pipe(response);
    return;
  }

  if (request.url === "/proxy/pos" && request.method === "POST") {
    await proxyPos(request, response);
    return;
  }

  sendJson(response, 404, { error: "NOT_FOUND" });
});

server.listen(port, host, () => {
  console.log(`POS mobileapi simulator: http://${host}:${port}/`);
});
