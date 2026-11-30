.PHONY: up down verify

up:
	./scripts/start.sh

down:
	docker compose down

verify:
	mvn -q -B verify
