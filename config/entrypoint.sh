#!/bin/sh
set -eu

BUCKET="${S3_BUCKET}"
ACCESS_KEY="${RUSTFS_ACCESS_KEY}"
SECRET_KEY="${RUSTFS_SECRET_KEY}"
REGION="${S3_REGION}"
BASE_URL="http://127.0.0.1:9000"
POLICY_JSON=$(sed "s|\${BUCKET}|${BUCKET}|g" /rustfs-policy.json)

s3_curl() {
  curl --user "${ACCESS_KEY}:${SECRET_KEY}" --aws-sigv4 "aws:amz:${REGION}:s3" "$@"
}

s3_put() {
  label="$1"; url="$2"; shift 2
  if out=$(s3_curl -sS --fail-with-body -X PUT "${url}" "$@" 2>&1); then
    echo "[rustfs-init] ${label}"
  else
    echo "[rustfs-init] Failed: ${label}: ${out}" >&2
  fi
}

(
  set +e
  until curl -sf "${BASE_URL}/health/ready" >/dev/null 2>&1; do sleep 1; done

  s3_curl -sf -I "${BASE_URL}/${BUCKET}" >/dev/null ||
    s3_put "Created bucket '${BUCKET}'" "${BASE_URL}/${BUCKET}"

  s3_curl -sf "${BASE_URL}/${BUCKET}?policy" >/dev/null ||
    s3_put "Applied public-read policy for '${BUCKET}/events/*'" "${BASE_URL}/${BUCKET}?policy" \
      -H "Content-Type: application/json" -d "${POLICY_JSON}"
) &

exec /entrypoint.sh /usr/bin/rustfs
