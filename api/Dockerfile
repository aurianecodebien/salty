FROM golang:1.27-alpine AS build

WORKDIR /src

COPY go.mod ./
RUN go mod download

COPY . ./
RUN CGO_ENABLED=0 GOOS=linux go build -o /out/salty-api .

FROM alpine:3.22

RUN adduser -D -H app

WORKDIR /app

COPY --from=build /out/salty-api /app/salty-api

USER app

EXPOSE 8080

ENTRYPOINT ["/app/salty-api"]
