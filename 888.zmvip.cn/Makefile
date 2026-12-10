.PHONY: web server dev-web build-web build-server

web:
	cd web && npm run dev

server:
	cd server && go run ./cmd/server

build-web:
	cd web && npm run typecheck && npm run build

build-server:
	cd server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
		go build -trimpath -ldflags "-s -w" -o bin/zmvip888-server ./cmd/server

check:
	cd web && npm run typecheck
	cd server && go test ./...
