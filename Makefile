.PHONY: up down infra backend frontend test

up:
	docker compose up --build

down:
	docker compose down

infra:
	docker compose -f docker-compose.dev.yml up -d

backend:
	cd backend && ./gradlew bootRun --args='--spring.profiles.active=dev'

frontend:
	cd frontend && npm run dev

test:
	cd backend && ./gradlew test && cd ../frontend && npm test -- --run
