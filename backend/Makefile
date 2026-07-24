.PHONY: up down restart logs test test-clean build run clean db-reset db-reset-dev help

include .env
export


up:
	docker compose up -d


down:
	docker compose down


restart:
	docker compose down -v
	docker compose up -d


logs:
	docker compose logs -f


run:
	./mvnw spring-boot:run -Dspring-boot.run.profiles=dev


test: up
	./mvnw test -Dspring.profiles.active=test


test-clean: db-reset
	$(MAKE) test


build:
	./mvnw clean package -DskipTests


clean:
	./mvnw clean


db-reset-test:
	docker exec deli-postgres psql -U $(POSTGRES_USER) -d $(POSTGRES_DB) -c "DROP DATABASE IF EXISTS $(POSTGRES_DB_TEST);"
	docker exec deli-postgres psql -U $(POSTGRES_USER) -d $(POSTGRES_DB) -c "CREATE DATABASE $(POSTGRES_DB_TEST);"

db-reset-dev:
	docker exec deli-postgres psql -U $(POSTGRES_USER) -d postgres -c "DROP DATABASE IF EXISTS $(POSTGRES_DB);"
	docker exec deli-postgres psql -U $(POSTGRES_USER) -d postgres -c "CREATE DATABASE $(POSTGRES_DB);"

help:
	@echo "Available targets:"
	@echo "  up            - start dev infra (postgres, minio, mailpit)"
	@echo "  down          - stop dev infra"
	@echo "  restart       - wipe volumes and restart infra clean"
	@echo "  logs          - tail all container logs"
	@echo "  run           - run the app locally (dev profile)"
	@echo "  test          - run tests (starts infra first if needed)"
	@echo "  test-clean    - wipe test db, then run tests"
	@echo "  build         - build the jar (skip tests)"
	@echo "  clean         - clean build artifacts"
	@echo "  db-reset-test      - recreate test db only"
	@echo "  db-reset-dev  - recreate dev db only (data wiped, schema/seed reapplied on next run)"