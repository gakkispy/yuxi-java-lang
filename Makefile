# Yuxi-Know Java Microservices Makefile

.PHONY: help build clean install test proto run-auth run-all docker-nacos

help:
	@echo "Yuxi-Know Java Microservices - Available targets:"
	@echo "  make build         - Build all services"
	@echo "  make clean         - Clean all build artifacts"
	@echo "  make install       - Install all services to local Maven repo"
	@echo "  make test          - Run tests for all services"
	@echo "  make proto         - Generate code from proto files"
	@echo "  make run-auth      - Run auth-service"
	@echo "  make run-all       - Run all services (for testing)"
	@echo "  make docker-nacos  - Start Nacos and dependencies via docker-compose"
	@echo "  make docker-down   - Stop all Docker containers"

build:
	@echo "Building all services..."
	mvn clean package -DskipTests

clean:
	@echo "Cleaning all build artifacts..."
	mvn clean

install:
	@echo "Installing all services..."
	mvn clean install

test:
	@echo "Running tests..."
	mvn test

proto:
	@echo "Generating code from proto files..."
	cd proto && mvn clean compile

run-auth:
	@echo "Running auth-service..."
	cd auth-service && mvn spring-boot:run

run-user:
	@echo "Running user-service..."
	cd user-service && mvn spring-boot:run

run-chat:
	@echo "Running chat-service..."
	cd chat-service && mvn spring-boot:run

run-knowledge:
	@echo "Running knowledge-service..."
	cd knowledge-service && mvn spring-boot:run

docker-nacos:
	@echo "Starting Nacos and dependencies..."
	cd .. && docker compose up -d nacos postgres redis

docker-up:
	@echo "Starting all infrastructure services..."
	cd .. && docker compose up -d nacos postgres redis milvus neo4j minio

docker-down:
	@echo "Stopping all Docker services..."
	cd .. && docker compose down

docker-logs:
	@echo "Showing Nacos logs..."
	cd .. && docker compose logs -f nacos

# Development workflow
dev-setup: docker-up proto install
	@echo "Development environment ready!"

dev-clean: docker-down clean
	@echo "Development environment cleaned!"
