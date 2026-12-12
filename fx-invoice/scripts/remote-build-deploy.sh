#!/usr/bin/env bash
# Run on the Minikube host: builds the images, loads them into Minikube and applies the manifests.
set -euo pipefail

cd "$(dirname "$0")/.."
kubectl() { minikube kubectl -- "$@"; }

minikube addons enable ingress
kubectl -n ingress-nginx rollout status deployment/ingress-nginx-controller --timeout=180s

for service in fx-service invoice-service; do
  docker build -t "$service:1.0.0" "$service"
  minikube image load "$service:1.0.0" --overwrite=true
done

kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/
# the image tag does not change between builds, so restart to pick up the new image
for service in fx-service invoice-service; do
  kubectl -n fx-invoice rollout restart "deployment/$service"
done
for service in fx-service invoice-service; do
  kubectl -n fx-invoice rollout status "deployment/$service" --timeout=180s
done
kubectl -n fx-invoice get pods,svc,ingress
