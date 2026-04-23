# Smart Campus Sensor & Room Management API

A RESTful API built with **JAX-RS (Jersey 2)** and an embedded **Grizzly HTTP server** for the University of Westminster 5COSC022W module. The system helps campus facilities managers track rooms and the sensors inside them in real time.

---

## API Overview

The API manages three core resources. All data is stored in-memory using `ConcurrentHashMap` and `ArrayList` — no database is used.

| Resource | Path | Description |
|---|---|---|
| Discovery | `GET /` | API metadata and resource links |
| Rooms | `/rooms` | Campus room CRUD operations |
| Sensors | `/sensors` | Sensor registration and filtering |
| Readings | `/sensors/{id}/readings` | Historical sensor data (sub-resource) |

---

## Build & Run Instructions

### Prerequisites
- Java 11+
- Maven 3.6+

### Steps

```bash
# 1. Clone the repository
git clone https://github.com/UvinduWEE/smart-campus-api.git
cd smart-campus-api

# 2. Build the fat JAR
mvn clean package

# 3. Run the server
java -jar target/smart-campus-api-1.0-SNAPSHOT.jar
```

The server starts at: **http://localhost:8080/**

Press `ENTER` in the terminal to stop the server.

---

## Sample curl Commands

### 1. Discovery Endpoint
```bash
curl -X GET http://localhost:8080/
```

### 2. Get all rooms
```bash
curl -X GET http://localhost:8080/rooms
```

### 3. Create a new room
```bash
curl -X POST http://localhost:8080/rooms \
  -H "Content-Type: application/json" \
  -d '{"id":"SCI-201","name":"Science Lab 201","capacity":25}'
```

### 4. Create a sensor linked to a room
```bash
curl -X POST http://localhost:8080/sensors \
  -H "Content-Type: application/json" \
  -d '{"type":"Temperature","status":"ACTIVE","currentValue":20.0,"roomId":"LAB-101"}'
```

### 5. Filter sensors by type
```bash
curl -X GET "http://localhost:8080/sensors?type=CO2"
```

### 6. Post a sensor reading
```bash
curl -X POST http://localhost:8080/sensors/TEMP-001/readings \
  -H "Content-Type: application/json" \
  -d '{"value":23.7}'
```

### 7. Get reading history
```bash
curl -X GET http://localhost:8080/sensors/TEMP-001/readings
```

### 8. Attempt to delete a room with sensors (triggers 409)
```bash
curl -X DELETE http://localhost:8080/rooms/LIB-301
```

### 9. Attempt to create sensor with invalid roomId (triggers 422)
```bash
curl -X POST http://localhost:8080/sensors \
  -H "Content-Type: application/json" \
  -d '{"type":"CO2","status":"ACTIVE","currentValue":0,"roomId":"FAKE-999"}'
```

### 10. Post reading to MAINTENANCE sensor (triggers 403)
```bash
curl -X POST http://localhost:8080/sensors/OCC-001/readings \
  -H "Content-Type: application/json" \
  -d '{"value":5.0}'
```

---

## Report: Question Answers

### Part 1 — JAX-RS Resource Lifecycle

By default, JAX-RS creates a brand new instance of each resource class for every single incoming HTTP request. This is important because it means you cannot store any data inside a resource class and expect it to survive to the next request — it simply won't be there.

To get around this, I created a `DataStore` singleton class that holds all the rooms, sensors, and readings for the entire lifetime of the server. Every resource class accesses this single shared instance. I chose `ConcurrentHashMap` over a regular `HashMap` because multiple HTTP requests can arrive at the same time, and `ConcurrentHashMap` handles concurrent reads safely without locking everything down. For write operations like adding a new reading to a list, I used a `synchronized` block to prevent two simultaneous requests from corrupting the data.

---

### Part 1 — HATEOAS

HATEOAS stands for Hypermedia As The Engine Of Application State. The idea is that instead of just returning raw data, the API also tells the client where it can go next by including navigable links directly in the response.

For example, my discovery endpoint at `GET /` returns not just the API name and version, but also the exact paths to the rooms and sensors collections. A developer exploring the API does not need to rely on separate documentation to find resources — the API points the way itself. It also means that if the URL structure ever changes in the future, clients that follow the links will automatically adapt rather than breaking, which reduces the coupling between the client and the server significantly.

---

### Part 2 — Returning IDs vs Full Objects

Returning only IDs when listing rooms produces a much smaller response, which saves bandwidth. However, it forces the client to make a separate GET request for every single ID just to get the actual room details — this is the classic N+1 problem and can make the application feel noticeably slow.

Returning full room objects means slightly more data per response, but the client gets everything it needs in a single round trip. Since room objects in this API are small — just an id, name, capacity, and a list of sensor IDs — returning the full object is clearly the better trade-off. The bandwidth difference is negligible and the client experience is much smoother.

---

### Part 2 — Is DELETE Idempotent?

Yes, the DELETE operation in my implementation is idempotent. The first time you send a DELETE request for a room that exists, the room is removed and the server responds with `204 No Content`. If you send the exact same request again, the room is already gone, so the server returns `404 Not Found`. Either way, the end result is the same — the room no longer exists in the system.

This satisfies the RFC 9110 definition of idempotency: the server state is identical regardless of whether the request was sent once or multiple times. The client receives a different status code on repeated calls, but no unintended side effects occur.

---

### Part 3 — What Happens With the Wrong Content-Type?

If a client sends a request with `Content-Type: text/plain` or `application/xml` to an endpoint annotated with `@Consumes(MediaType.APPLICATION_JSON)`, JAX-RS automatically rejects it before the request even reaches the resource method. The framework responds with `415 Unsupported Media Type` on its own, without any manual checking needed in my code. This is one of the benefits of letting the framework handle content negotiation — the API is protected from unexpected input formats automatically.

---

### Part 3 — Why @QueryParam Instead of a Path Segment?

Using `/sensors?type=CO2` is a much better design than `/sensors/type/CO2` for filtering, and here is why.

The base resource `/sensors` represents the entire sensors collection. A query parameter just adjusts the view of that collection — it does not create a new resource. A path segment like `/type/CO2` falsely implies that `type/CO2` is a nested resource with its own identity, which is semantically wrong.

Query parameters are also optional by nature. Leaving out `?type=` simply returns all sensors. You cannot leave out a path segment without completely changing the route. And if you ever need to filter by multiple criteria at once — for example `?type=CO2&status=ACTIVE` — query parameters handle that cleanly. Path-based filtering becomes unmanageable very quickly in that scenario.

---

### Part 4 — Sub-Resource Locator Benefits

Without the sub-resource locator pattern, every endpoint for rooms, sensors, and readings would have to live inside one enormous resource class. That class would grow to thousands of lines, become nearly impossible to read, and be very difficult to test in isolation.

By using a sub-resource locator, `SensorResource` handles everything related to sensors — creating, listing, deleting. When a request comes in for `/sensors/{id}/readings`, it simply delegates to a dedicated `SensorReadingResource` class that only has to think about readings. Each class has a single clear responsibility. This makes the codebase much easier to navigate, test independently, and extend in the future without touching unrelated code.

---

### Part 5 — Why 422 Instead of 404?

`404 Not Found` is meant to say that the resource at the requested URL does not exist. But when someone tries to create a sensor with a `roomId` that does not exist, the URL `/sensors` is perfectly valid — it is there and working. The problem is not the URL, it is inside the request body: a reference to a room that cannot be resolved.

`422 Unprocessable Entity` was designed exactly for this situation. It tells the client: "I understood your request, I can see it is valid JSON, but the data inside it references something that does not exist in the system." That is a far more honest and useful response than a misleading 404, which would make the client think the endpoint itself is missing.

---

### Part 5 — Security Risks of Exposing Stack Traces

A Java stack trace contains a surprising amount of sensitive internal information that you really do not want to hand to an attacker.

It reveals the exact names of your packages and classes, exposing your application's internal architecture. It shows which third-party libraries you are using along with their exact version numbers — an attacker can immediately search for known CVEs targeting those specific versions. It also shows file paths and line numbers, pointing an attacker to exactly where in the code something failed, which can help them craft a targeted exploit.

My `GlobalExceptionMapper` catches every unhandled error, logs the full details on the server side where only I can see them, and sends back a simple, generic message to the client. The attacker learns nothing useful.

---

### Part 5 — Why Use Filters for Logging?

The alternative would be to manually add a `Logger.info()` call at the beginning and end of every single resource method. That is repetitive, easy to forget when adding new endpoints, and pollutes the business logic with infrastructure concerns that have nothing to do with the actual purpose of the method.

A JAX-RS filter runs automatically for every request and response across the entire API without touching a single resource method. It is registered once and works everywhere instantly. The log format is guaranteed to be consistent. And if I ever need to change what gets logged — adding a timestamp, for example — I change it in exactly one place rather than hunting through every method in the codebase.
