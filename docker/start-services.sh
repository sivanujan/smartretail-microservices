#!/bin/bash
set -eu
pids=()
shutdown() {
  trap - EXIT TERM INT
  kill "${pids[@]}" 2>/dev/null || true
  wait || true
}
trap shutdown EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
start() {
  local service=$1 port=$2 database=${3:-}
  (
    export SERVER_PORT="$port"
    if [[ -n "$database" ]]; then
      export DB_URL="jdbc:postgresql://${DB_HOST:-postgres}:${DB_PORT:-5432}/$database"
    fi
    exec java -Xms32m "-Xmx${SERVICE_HEAP:-192m}" -jar "/app/$service.jar"
  ) &
  pids+=("$!")
}
start discovery-server 8761
for ((i=0; i<120; i++)); do
  if wget -q --spider http://localhost:8761/actuator/health; then break; fi
  kill -0 "${pids[0]}" || exit 1
  sleep 1
done
wget -q --spider http://localhost:8761/actuator/health
start product-service 8081 product_db
start customer-service 8082 customer_db
start order-service 8083 order_db
start payment-service 8084 payment_db
start inventory-service 8085 inventory_db
start api-gateway 8080
wait -n || exit $?
exit 1
