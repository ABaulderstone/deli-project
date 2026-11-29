.PHONY: up down restart logs test test-unit test-clean build run clean db-reset db-reset-dev help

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
	./mvnw verify -Dspring.profiles.active=test


test-unit:
	./mvnw test -Dspring.profiles.active=test


test-clean: db-reset-test
	$(MAKE) test


build:
	./mvnw clean package -DskipTests


clean:
	./mvnw clean


SQLCMD = docker exec -e SQLCMDPASSWORD="$(DB_PASSWORD)" deli-mssql /opt/mssql-tools18/bin/sqlcmd -S localhost -U $(DB_USERNAME) -C -b -Q

db-reset-test:
	@$(SQLCMD) "IF DB_ID('$(DB_NAME_TEST)') IS NOT NULL BEGIN ALTER DATABASE [$(DB_NAME_TEST)] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$(DB_NAME_TEST)]; END; CREATE DATABASE [$(DB_NAME_TEST)];"

db-reset-dev:
	@$(SQLCMD) "IF DB_ID('$(DB_NAME)') IS NOT NULL BEGIN ALTER DATABASE [$(DB_NAME)] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$(DB_NAME)]; END; CREATE DATABASE [$(DB_NAME)];"

help:
	@echo "Available targets:"
	@echo "  up            - start dev infra (sql server, minio, mailpit)"
	@echo "  down          - stop dev infra"
	@echo "  restart       - wipe volumes and restart infra clean"
	@echo "  logs          - tail all container logs"
	@echo "  run           - run the app locally (dev profile)"
	@echo "  test          - run unit + integration tests (starts infra first if needed)"
	@echo "  test-unit     - run unit tests only (no *IT classes, no infra needed)"
	@echo "  test-clean    - wipe test db, then run tests"
	@echo "  build         - build the jar (skip tests)"
	@echo "  clean         - clean build artifacts"
	@echo "  db-reset-test      - recreate test db only"
	@echo "  db-reset-dev  - recreate dev db only (data wiped, schema/seed reapplied on next run)"