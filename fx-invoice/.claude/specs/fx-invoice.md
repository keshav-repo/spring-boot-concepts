# Aim 
Aim of this project is to learning kubernates. 

# Phase-1
Phase 1 is to create the microservice using below details. 

# Project name
fx-invoice

## Idea
Service 1: invoice-service (Public Entry Point)
	• Endpoint: GET /api/invoice?amount=100&currency=USD
	• What it does: Takes an amount in a foreign currency, calls fx-service to convert it to INR, adds 18% GST, and returns a simple JSON receipt (along with the Pod hostname so you can see load balancing).

Service 2: fx-service (Internal Worker)
	• Endpoint: GET /api/rate/{currency}
	• What it does: Uses a hardcoded Map in Java (e.g., USD -> 84.0, EUR -> 91.0, GBP -> 106.0) and returns the exchange rate.

## invoice-service

### API Specification
    • Endpoint: GET /api/invoice
    • Query Parameters:
        • amount (double, optional, defaults to 100.0) — The base amount in the foreign currency.
        • currency (string, optional, defaults to USD) — The 3-letter currency code (USD, EUR, GBP).
    ```less
    GET /api/invoice?amount=100&currency=USD
    {
        "currency": "USD",
        "baseInr": 8400.0,
        "gstPercentage": 18.0,
        "gstInr": 1512.0,
        "totalInr": 9912.0
    }
    ```
## fx-service 

### API Specification
• Endpoint: GET /api/rate/{currency}
• Path Variable:
	• currency (string, case-insensitive) — The 3-letter currency code (USD, EUR, GBP).
```less
GET /api/rate/USD
{
  "currency": "USD",
  "rate": 84.0
}
```

#### Use pring Initializr to initiate project. 
For example
```
curl -sS --fail https://start.spring.io/starter.zip \
  -d type=maven-project -d language=java \
  -d bootVersion=4.2.0 -d javaVersion=21 \
  -d groupId=com.example -d artifactId=invoice-service -d name=invoice-service \
  -d packageName=com.example.invoice \
  -d dependencies=web,actuator \
  -o invoice-service.zip
unzip invoice-service.zip -d invoice-service && rm invoice-service.zip
```
Add particular dependency as needed. 

### Plugin/skill to use 
Spring Boot Template

## Phase -2
In phase 2, we will be doing changes so that we can do deployment in k8s. Make proper assumption. And deploy the backend app. 

### Minikube/kubernates location 
192.168.1.6
```
ssh -i ~/.ssh/ubuntu_home_key keshav@192.168.1.12 
```
Make proper assumption on how to build and deploy app. 

## Outcome 
We should be able to hit api from mac that will bring the response. 

#### If you find anything missing, make proper assumption
