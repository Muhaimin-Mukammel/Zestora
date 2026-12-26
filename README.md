
# Zestora - An E-commerce website Backend

# file structure : 
```
E-commerse/
├── .mvn/
│   └── wrapper/
├── auth-service/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
|   |── .dockerignore
│   ├── Dockerfile
│   └── pom.xml
├── gateway-eventbus/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
|   |── .dockerignore
│   ├── Dockerfile
│   └── pom.xml
├── infrastructure/
│   ├── postgres/
│   ├── redis/
├── merchant-mode/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
|   |── .dockerignore
│   ├── Dockerfile
│   └── pom.xml
├── user-mode/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
|   |── .dockerignore
│   ├── Dockerfile
│   └── pom.xml
├── docker-compose.yml
├── pom.xml
├── mvnw
├── mvnw.cmd
├── LICENSE
├── .gitattributes
└── .gitignore

```

# Architecture :
<div align="center">
<img width="402" height="612" alt="image" src="https://github.com/user-attachments/assets/28b830ab-7afc-48ff-903f-0a53c4dd67a0" />
</div>

## 1. Routing, RateLimiting, Authentication :
### Routing : 
As Zestora is a big Microservice project, for a clean and modular architecture, I used Spring Cloud Framework for the routing and the gateway-eventBus act as the single point of entrence. Spring Cloud Gateway sits in front on port 8080 and has 3 routes : usermode, merchant mode, auth-service.
### RateLimiting : 
Zestora has a rate limiter at the gateway. It uses a distributed token-bucket algorithm backed by Redis, and a Lua script makes the consume and refill steps atomic. The limiter supports two kinds of policies: custom policies for specific endpoints, and a default policy for everything else. Requests are identified by user ID when authenticated, and by client IP otherwise. Behind a trusted proxy, the client IP is read from X-Forwarded-For. Resolved policies are cached with Caffeine for fast lookups. When a request goes over its limit, the gateway returns HTTP 429 with X-RateLimit-Limit and Retry-After headers.
> A policy is simply a set of limits packed into a class.
### Authentication : 
Authentication in Zestora is handled by a dedicated auth-service using Spring Security and JWT (jjwt). Users register and log in via the auth endpoints; passwords are stored with BCrypt hashing. On successful login the service issues a short-lived JWT containing the user’s ID, email, username, and role. Protected requests must include this token as Authorization: Bearer …; a filter validates it and sets the security context, and the gateway shares the same JWT secret so it can enforce the token before traffic reaches other services.
## 2. Database Schema :
### User-Mode Database Schema :
<div align="center">
<img width="806" height="800" alt="image" src="https://github.com/user-attachments/assets/0864a18e-3450-4c5e-bbb4-5b431bebf5d2" />
</div>

Explanation :-

- User Management (user, Address): Stores customer profiles and links them to multiple addresses (OneToMany Relationship).
- Product Catalog (product): Manages items, pricing, status, and descriptions (linked via publicStoreId).
- Shopping Cart (cart, cartItem): Tracks active user carts and the specific product quantities selected before checkout.
- Order Processing (order, order_item): Captures completed orders and item snapshots (price/name at the time of purchase) to protect history from later product updates.
- Transactions (transaction): Logs payment details, methods, amounts, and statuses linked directly to orders.

### Merchant-Mode Database Schema :
<div align="center">
<img width="688" height="673" alt="image" src="https://github.com/user-attachments/assets/4ad0d305-e771-4fa2-8152-dfd6e20c0f6d" />
</div>

Explanation :-

- Merchant Management (MerchantAccount): Stores merchant profiles with contact details, status, and timestamps.
- Store Management (Store, StoreAddress, StoreContact): Defines stores linked to a merchant, with address details and contact information (one-to-one for address/contact).
- Sales Tracking (StoreSales, StoreSalesItem): Records store sales summaries by time period and the individual product items sold (with name/quantity/amount snapshots).
- Product & Inventory: Products belong to a store; each has a one-to-one Inventory tracking onHand, reserved, and available stock. Changes go through domain methods (restock, reserve, confirm, release).
- Stock Reservation: Temporary holds on inventory for a client/order. Tracks quantity, status (ACTIVE → CONFIRMED/RELEASED/EXPIRED), and expiry. Confirm reduces both reserved & onHand; release/expire only frees reserved.

# Testing :
## 1. Unit Tests :
Unit tests are present across the core modules and only cover domain entities and service implementations. Specially stock reservation lifecycle (including optimistic-locking retries) is tested with extra care. All tests follow the Arrange-Act-Assert (AAA) pattern. Dependencies are mocked where needed, the method under test is invoked, and the results or exceptions are verified to ensure expected behavior.
> More type of tests will be added as the project slowly progress
## Codebase Details :
<div align="center">
<img width="1548" height="467" alt="image" src="https://github.com/user-attachments/assets/40efb4d2-9b2c-4822-8242-a264b2c9b3ef" />
</div>

> More is scheduled and will be added as the project slowly progress

---

<div align="center">
Author : Muhaimin Mukammel 
</div>
