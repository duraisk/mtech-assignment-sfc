#!/usr/bin/env bash
# -----------------------------------------------------------------------------
# trivy-scan.sh
#
# Runs three classes of Trivy scans against this project:
#   1. Filesystem scan  - catches vulnerable Maven dependencies before build.
#   2. Image scan       - scans the built Docker images for OS + lib CVEs.
#   3. Config scan      - checks Dockerfiles, K8s manifests and Helm chart
#                         for misconfigurations.
#
# Results are written as JSON to ./security/reports for archival and as a
# human-readable table to stdout. The script fails (non-zero exit) if any
# HIGH or CRITICAL vulnerabilities are found, so it is safe to drop into CI.
# -----------------------------------------------------------------------------
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REPORTS="$ROOT/security/reports"
mkdir -p "$REPORTS"

AUTH_IMG="valignit/auth-service:1.0.0"
PROD_IMG="valignit/product-service:1.0.0"

echo "==> 1/3  Filesystem (dependency) scan"
trivy fs \
  --scanners vuln,secret \
  --severity HIGH,CRITICAL \
  --exit-code 1 \
  --format table \
  "$ROOT/auth-service" | tee "$REPORTS/auth-fs.txt"

trivy fs \
  --scanners vuln,secret \
  --severity HIGH,CRITICAL \
  --exit-code 1 \
  --format table \
  "$ROOT/product-service" | tee "$REPORTS/product-fs.txt"

echo "==> 2/3  Container image scan"
trivy image \
  --severity HIGH,CRITICAL \
  --ignore-unfixed \
  --exit-code 1 \
  --format table \
  "$AUTH_IMG" | tee "$REPORTS/auth-image.txt"

trivy image \
  --severity HIGH,CRITICAL \
  --ignore-unfixed \
  --exit-code 1 \
  --format table \
  "$PROD_IMG" | tee "$REPORTS/product-image.txt"

# Also produce JSON for downstream tools / SBOM pipelines.
trivy image --format json --output "$REPORTS/auth-image.json"    "$AUTH_IMG"
trivy image --format json --output "$REPORTS/product-image.json" "$PROD_IMG"

echo "==> 3/3  IaC / config scan"
trivy config \
  --severity HIGH,CRITICAL \
  --exit-code 1 \
  "$ROOT/k8s"   | tee "$REPORTS/k8s-config.txt"

trivy config \
  --severity HIGH,CRITICAL \
  --exit-code 1 \
  "$ROOT/helm/microservices-app" | tee "$REPORTS/helm-config.txt"

trivy config \
  --severity HIGH,CRITICAL \
  --exit-code 1 \
  "$ROOT/auth-service/Dockerfile" \
  "$ROOT/product-service/Dockerfile" | tee "$REPORTS/dockerfile-config.txt"

echo "All scans passed. Reports saved under $REPORTS/"
