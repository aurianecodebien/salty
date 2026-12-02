FROM golang:1.27-alpine AS build

WORKDIR /src

COPY go.mod go.sum ./
RUN go mod download

COPY . ./
RUN CGO_ENABLED=0 GOOS=linux go build -o /out/salty-api ./cmd/api \
    && CGO_ENABLED=0 GOOS=linux go build -o /out/salty-migrate ./cmd/migrate

FROM alpine:3.22

RUN adduser -D -H app

WORKDIR /app

COPY --from=build /out/salty-api /app/salty-api
COPY --from=build /out/salty-migrate /app/salty-migrate

USER app

EXPOSE 8080

ENTRYPOINT ["/app/salty-api"]
