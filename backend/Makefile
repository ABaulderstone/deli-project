.PHONY: up down restart logs test test-unit test-clean build image run clean wipe-dev db-clear-dev db-reset-dev db-reset-test upload-image help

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


# the production container image (Dockerfile's runtime stage)
image:
	docker build -t deli-api .


SQLCMD = docker exec -e SQLCMDPASSWORD="$(DB_PASSWORD)" deli-mssql /opt/mssql-tools18/bin/sqlcmd -S localhost -U $(DB_USERNAME) -C -b -Q

db-reset-test:
	@$(SQLCMD) "IF DB_ID('$(DB_NAME_TEST)') IS NOT NULL BEGIN ALTER DATABASE [$(DB_NAME_TEST)] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$(DB_NAME_TEST)]; END; CREATE DATABASE [$(DB_NAME_TEST)];"

db-reset-dev:
	@$(SQLCMD) "IF DB_ID('$(DB_NAME)') IS NOT NULL BEGIN ALTER DATABASE [$(DB_NAME)] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$(DB_NAME)]; END; CREATE DATABASE [$(DB_NAME)];"
	@echo "Dev DB recreated empty. 'make run' re-applies migrations and seeds users + the sample catalog."

# Wipes all local dev data: the dev DB (dropped and recreated), every Azurite blob and every
# Mailpit email. E.g. after the CRM's smoke tests. The next 'make run' migrates and reseeds.
wipe-dev:
	@scripts/wipe-dev.sh

# Deletes every row but keeps the schema and Flyway history (children before parents, as in
# src/test/resources/sql/cleanup.sql). Faster than db-reset-dev, and no migrations re-run.
DEV_TABLES_IN_DELETE_ORDER = rate_limit_counters shop_opening_hours site_banner product_images product_variants products categories mfa_recovery_codes user_mfa refresh_tokens password_reset_tokens recovery_email_tokens users

db-clear-dev:
	@$(SQLCMD) "USE [$(DB_NAME)]; $(foreach table,$(DEV_TABLES_IN_DELETE_ORDER),DELETE FROM $(table);)"
	@echo "Dev DB data cleared. Restart the app ('make run') to reseed users + the sample catalog."

# Manual test of the image upload against the running dev API (no PRODUCT/FILE: lists products)
upload-image:
	@scripts/upload-image.sh "$(PRODUCT)" "$(FILE)" "$(ALT)"


help:
	@echo "Available targets:"
	@echo "  up             - start dev infra (sql server, azurite, mailpit)"
	@echo "  down           - stop dev infra"
	@echo "  restart        - wipe volumes and restart infra clean"
	@echo "  logs           - tail all container logs"
	@echo "  run            - run the app locally (dev profile; seeds users, and the sample catalog if it's empty)"
	@echo "  test           - run unit + integration tests (starts infra first if needed)"
	@echo "  test-unit      - run unit tests only (no *IT classes, no infra needed)"
	@echo "  test-clean     - wipe test db, then run tests"
	@echo "  build          - build the jar (skip tests)"
	@echo "  clean          - clean build artifacts"
	@echo "  image          - build the production container image (deli-api)"
	@echo "  wipe-dev       - wipe all dev data: db, Azurite blobs, Mailpit (next 'make run' reseeds)"
	@echo "  db-clear-dev   - delete all dev rows, keep the schema (blobs stay; next 'make run' reseeds)"
	@echo "  db-reset-dev   - drop and recreate the dev db (next 'make run' migrates and reseeds)"
	@echo "  db-reset-test  - drop and recreate the test db"
	@echo "  upload-image   - upload a product image to the running dev API: PRODUCT=<id> FILE=<path> [ALT=...]"
