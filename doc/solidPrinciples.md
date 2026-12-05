# GamesUP — SOLID Principles

This document explains how the five SOLID principles are applied in the GamesUP back end (Spring Boot REST API). For each principle: a short definition, then one or two examples taken from the code.

| Principle | Applied? | Main examples |
|---|:---:|---|
| S — Single Responsibility | ✅ | Controller / service / repository / mapper layers; `StockService` owns the stock rules |
| O — Open/Closed | ✅ | Exception hierarchy handled by `GlobalExceptionHandler`; `UserCredentialsChangedEvent` |
| L — Liskov Substitution | ✅ | Business exceptions; `DatabaseUserDetailsService` |
| I — Interface Segregation | ✅ (limited scope) | Narrow framework interfaces (`UserDetailsService`, `PasswordEncoder`); small repositories |
| D — Dependency Inversion | ✅ | Constructor injection; `PasswordEncoder`, `JwtEncoder` and `ApplicationEventPublisher` abstractions |

Paths below are relative to `gamesUP/src/main/java/com/gamesup/`.

---

## S — Single Responsibility Principle

**Definition.** A class has only one reason to change, that is, one responsibility. A class that mixes HTTP, business rules and data access must be changed for any of these reasons, and is hard to test.

**Example 1 — one layer, one role.** Each feature package (`game/`, `purchase/`, `stock/`…) separates the same roles:

| Class | Responsibility |
|---|---|
| `CategoryController` | HTTP only: routes, status codes, `@Valid`, `Location` header |
| `CategoryService` | Business rules (unique name, no deletion while games use the category), transactions |
| `CategoryRepository` | Data access (Spring Data JPA) |
| `CategoryMapper` | Conversion entity ↔ DTO |
| `GlobalExceptionHandler` | Conversion of business exceptions into HTTP responses (`ProblemDetail`) |

The controller holds no business logic and the service knows nothing about HTTP:

```java
// purchase/MyPurchaseController.java — HTTP only, the rules are in PurchaseService
@PostMapping
public ResponseEntity<PurchaseResponse> create(@AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody CreatePurchaseRequest request) {
    PurchaseResponse response = purchaseService.create(jwt.getSubject(), request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}").buildAndExpand(response.id()).toUri();
    return ResponseEntity.created(location).body(response);
}
```

**Example 2 — each rule lives in one place.** Paying a purchase removes items from the stock. `PurchaseService` does not change the stocks itself: it delegates to `StockService`, the only class that knows the stock rules (all or nothing, never negative). The `Stock` entity, in turn, keeps its quantity and status consistent.

```java
// purchase/PurchaseService.java
private void pay(Purchase purchase) {
    stockService.removePurchasedQuantities(sumQuantitiesByEdition(purchase));
    purchase.markAsPaid();
}

// stock/Stock.java — quantity and status only change together
public void decreaseQuantity(int amount) {
    requirePositive(amount);
    if (amount > quantity) {
        throw new IllegalStateException("Cannot remove " + amount + " item(s): only " + quantity + " in stock");
    }
    quantity -= amount;
    refreshStatus();
}
```

---

## O — Open/Closed Principle

**Definition.** A class is open for extension but closed for modification: a new behaviour is added by writing new code, not by editing code that already works (and is tested).

**Example 1 — exception hierarchy.** `GlobalExceptionHandler` does not list every business exception. It handles three abstract base classes, each mapped to one status code:

```java
// common/GlobalExceptionHandler.java
@ExceptionHandler(ResourceNotFoundException.class)
public ProblemDetail handleNotFound(ResourceNotFoundException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
}
// + ResourceConflictException → 409, BusinessRuleException → 409
```

Adding a new error means writing one new class that extends `ResourceNotFoundException`; the handler is not modified. All the `*NotFoundException` classes (`GameNotFoundException`, `NoteNotFoundException`, `StockNotFoundException`…) were added this way.

```java
// purchase/exception/PurchaseNotFoundException.java
public class PurchaseNotFoundException extends ResourceNotFoundException {
    public PurchaseNotFoundException(String id) {
        super("Purchase not found: " + id);
    }
}
```

**Example 2 — domain event.** When a password changes or an account is anonymized, `UserService` publishes a `UserCredentialsChangedEvent`. `RefreshTokenService` listens to it and revokes the user's refresh tokens:

```java
// user/UserService.java
eventPublisher.publishEvent(new UserCredentialsChangedEvent(user.getId()));

// auth/refresh/RefreshTokenService.java
@EventListener
@Transactional
public void revokeAllOnCredentialsChange(UserCredentialsChangedEvent event) {
    revokeAllForUser(event.userId());
}
```

Another reaction (e.g. sending a security email) would be a new `@EventListener`, without touching `UserService`.

---

## L — Liskov Substitution Principle

**Definition.** A subclass (or an implementation) can replace its parent type anywhere without breaking the expected behaviour: it accepts the same inputs, keeps the same guarantees and never refuses an inherited method.

Inheritance is used only in a few places in GamesUP (entities and services do not inherit from each other). Where it is used, the substitution holds:

**Example 1 — business exceptions.** Every subclass of `ResourceNotFoundException`, `ResourceConflictException` or `BusinessRuleException` only builds its message and overrides nothing. Any `PurchaseNotFoundException`, `GameNotFoundException`… can be used where a `ResourceNotFoundException` is expected, and `GlobalExceptionHandler` treats them all the same way (404), without `instanceof` tests.

**Example 2 — framework contracts.** `DatabaseUserDetailsService` implements Spring Security's `UserDetailsService` and respects its contract: it returns a `UserDetails` or throws `UsernameNotFoundException` when the email is unknown. Spring's `DaoAuthenticationProvider` uses it like any other implementation. In the same way, `GlobalExceptionHandler` extends `ResponseEntityExceptionHandler` and overrides `handleMethodArgumentNotValid` only to add the list of invalid fields: it still returns a 400 `ProblemDetail` through `handleExceptionInternal`, as the parent does.

```java
// security/DatabaseUserDetailsService.java
@Override
public UserDetails loadUserByUsername(String email) {
    User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    ...
}
```

---

## I — Interface Segregation Principle

**Definition.** A class must not depend on methods it does not use. Several small, focused interfaces are better than one interface that covers unrelated uses.

The application defines few interfaces of its own: there is a single implementation of each service, so adding interfaces would be over-engineering. The principle shows in the interfaces the code depends on:

**Example 1 — narrow framework interfaces.** Each class depends on an interface that offers just what it needs:

| Class | Depends on | Methods used |
|---|---|---|
| `DatabaseUserDetailsService` | implements `UserDetailsService` | `loadUserByUsername` only |
| `UserService` | `PasswordEncoder` | `encode` |
| `UserService` | `ApplicationEventPublisher` | `publishEvent` |
| `JwtService` | `JwtEncoder` | `encode` |

`UserService` does not depend on the whole security configuration nor on `RefreshTokenService`: only on these two small interfaces.

**Example 2 — focused repositories.** Each repository is dedicated to one entity and declares only the extra queries its service needs (e.g. `UserRepository.findByEmail` / `existsByEmail`, `PurchaseRepository.findByIdAndUserId`). The `JpaRepository` parent is wide by design; this is a Spring Data convention, not a violation.

---

## D — Dependency Inversion Principle

**Definition.** Business code (high level) must not depend on technical details (low level): both depend on abstractions. A class receives its dependencies instead of creating them.

**Example 1 — constructor injection.** Every controller and service receives its dependencies through its constructor, in `final` fields. There is no `@Autowired` on fields and no `new` of a dependency in a service. A unit test can therefore build the class with mocks: `new PurchaseService(purchaseRepository, purchaseMapper, userService, editionService, stockService)`.

```java
// stock/StockService.java
private final StockRepository stockRepository;
private final StockMapper stockMapper;
private final EditionService editionService;

public StockService(StockRepository stockRepository, StockMapper stockMapper, EditionService editionService) {
    ...
}
```

**Example 2 — abstractions for technical details.** `UserService` hashes passwords with the `PasswordEncoder` interface; the BCrypt choice is made in one place, `SecurityConfiguration`. Changing the algorithm does not change `UserService`.

```java
// security/SecurityConfiguration.java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

// user/UserService.java
user.setPassword(passwordEncoder.encode(request.password()));
```

The same applies to `JwtService`, which signs tokens through `JwtEncoder` (configured in `JwtConfiguration`), and to `UserService`, which depends on `ApplicationEventPublisher` rather than on `RefreshTokenService`: the `user` package does not depend on the `auth` package.

**Note.** Services also depend on concrete internal classes (`PurchaseService` → `StockService`, repositories). This is acceptable: these classes belong to the application, have one implementation and are easily mocked in tests. Abstractions are kept for technical details that may change (hashing, token signing, event delivery).
