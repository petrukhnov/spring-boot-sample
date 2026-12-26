# Inventory API manual test scenarios

Paste the request blocks into an IntelliJ HTTP Client `.http` file and run them in order. Start the auth service on port `8081` and inventory API on port `8082`. The examples use locally seeded demonstration accounts; access tokens expire after 15 minutes. Replace the sample timestamps if they are no longer in the future.

## Authenticate

Run these requests first. Each response stores its access token as a global HTTP Client variable.

```http
@authUrl = http://localhost:8081
@apiUrl = http://localhost:8082

### User 1 token
POST {{authUrl}}/oauth2/token
Authorization: Basic YXBpLXVzZXItMTpsb2NhbC11c2VyLXNlY3JldC0x
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&scope=api
> {% client.global.set("user1Token", response.body.access_token); %}

### User 2 token
POST {{authUrl}}/oauth2/token
Authorization: Basic YXBpLXVzZXItMjpsb2NhbC11c2VyLXNlY3JldC0y
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&scope=api
> {% client.global.set("user2Token", response.body.access_token); %}

### Manager token
POST {{authUrl}}/oauth2/token
Authorization: Basic YXBpLW1hbmFnZXItMTpsb2NhbC1tYW5hZ2VyLXNlY3JldC0x
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&scope=api
> {% client.global.set("managerToken", response.body.access_token); %}
```

Expected: all three token requests return `200` with an `access_token`.

## 1. Reservation capacity includes maintenance

Create a pool with two instances, then put one instance into maintenance. During that interval, only one unit is reservable. After the maintenance window, both units are available.

```http
### Create pool
POST {{apiUrl}}/api/manager/pools
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"manual-capacity-{{$uuid}}"}
> {% client.global.set("capacityPoolId", response.body.id); %}

### Add first instance
POST {{apiUrl}}/api/manager/pools/{{capacityPoolId}}/instances
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"hammer1"}
> {% client.global.set("capacityInstanceId", response.body.id); %}

### Add second instance
POST {{apiUrl}}/api/manager/pools/{{capacityPoolId}}/instances
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"hammer2"}

### Schedule maintenance on first instance: June 1, 2030, 10:00–11:00 UTC
POST {{apiUrl}}/api/manager/instances/{{capacityInstanceId}}/maintenance
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"startsAt":"2030-06-01T10:00:00Z","endsAt":"2030-06-01T11:00:00Z","reason":"manual test"}

### Reserve one unit during maintenance
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}
Content-Type: application/json

{"poolId":"{{capacityPoolId}}","quantity":1,"startsAt":"2030-06-01T10:00:00Z","endsAt":"2030-06-01T11:00:00Z"}

### Attempt to reserve a second unit during maintenance
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}
Content-Type: application/json

{"poolId":"{{capacityPoolId}}","quantity":1,"startsAt":"2030-06-01T10:00:00Z","endsAt":"2030-06-01T11:00:00Z"}

### Reserve both units outside maintenance
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}
Content-Type: application/json

{"poolId":"{{capacityPoolId}}","quantity":2,"startsAt":"2030-06-02T10:00:00Z","endsAt":"2030-06-02T11:00:00Z"}
```

Expected: pool, instances, maintenance, and the first and last reservations return `201`; the second overlapping reservation returns `409 Conflict`.

## 2. Reservations are owner-scoped, including for managers

Create a reservation as User 1. User 1 can list it; User 2 and a manager cannot list it or cancel it.

```http
### Create pool
POST {{apiUrl}}/api/manager/pools
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"manual-ownership-{{$uuid}}"}
> {% client.global.set("ownershipPoolId", response.body.id); %}

### Add one instance
POST {{apiUrl}}/api/manager/pools/{{ownershipPoolId}}/instances
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"drill1"}

### User 1 creates reservation
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}
Content-Type: application/json

{"poolId":"{{ownershipPoolId}}","quantity":1,"startsAt":"2030-06-03T10:00:00Z","endsAt":"2030-06-03T11:00:00Z"}
> {% client.global.set("ownedReservationId", response.body.id); %}

### User 1 lists reservations
GET {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}

### User 2 lists reservations
GET {{apiUrl}}/api/reservations
Authorization: Bearer {{user2Token}}

### User 2 attempts to cancel User 1 reservation
DELETE {{apiUrl}}/api/reservations/{{ownedReservationId}}
Authorization: Bearer {{user2Token}}

### Manager lists reservations
GET {{apiUrl}}/api/reservations
Authorization: Bearer {{managerToken}}

### Manager attempts to cancel User 1 reservation
DELETE {{apiUrl}}/api/reservations/{{ownedReservationId}}
Authorization: Bearer {{managerToken}}
```

Expected: creation returns `201`; User 1's list contains the reservation ID; neither other list contains it. Both cancellation attempts return `404 Not Found`.

## 3. Offboarding creates asynchronous, owner-scoped notifications

Two users reserve one unit each in a two-instance pool. A manager offboards one instance, reducing capacity below the reserved quantity. The async workflow must create one in-app notification for each affected user.

```http
### Create pool
POST {{apiUrl}}/api/manager/pools
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"manual-notification-{{$uuid}}"}
> {% client.global.set("notificationPoolId", response.body.id); %}

### Add first instance
POST {{apiUrl}}/api/manager/pools/{{notificationPoolId}}/instances
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"saw1"}
> {% client.global.set("offboardInstanceId", response.body.id); %}

### Add second instance
POST {{apiUrl}}/api/manager/pools/{{notificationPoolId}}/instances
Authorization: Bearer {{managerToken}}
Content-Type: application/json

{"name":"saw2"}

### User 1 reserves one unit
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user1Token}}
Content-Type: application/json

{"poolId":"{{notificationPoolId}}","quantity":1,"startsAt":"2030-06-04T10:00:00Z","endsAt":"2030-06-04T11:00:00Z"}
> {% client.global.set("user1ReservationId", response.body.id); %}

### User 2 reserves one unit
POST {{apiUrl}}/api/reservations
Authorization: Bearer {{user2Token}}
Content-Type: application/json

{"poolId":"{{notificationPoolId}}","quantity":1,"startsAt":"2030-06-04T10:00:00Z","endsAt":"2030-06-04T11:00:00Z"}
> {% client.global.set("user2ReservationId", response.body.id); %}

### Manager offboards one instance
DELETE {{apiUrl}}/api/manager/instances/{{offboardInstanceId}}
Authorization: Bearer {{managerToken}}

### Poll User 1 notifications until the impact event is processed
GET {{apiUrl}}/api/notifications
Authorization: Bearer {{user1Token}}

### Poll User 2 notifications until the impact event is processed
GET {{apiUrl}}/api/notifications
Authorization: Bearer {{user2Token}}

### Manager cannot read either user's notifications
GET {{apiUrl}}/api/notifications
Authorization: Bearer {{managerToken}}
```

Expected: setup and reservation requests return `201`; offboarding returns `204`. The outbox poller runs asynchronously (default interval: one second), so repeat the notification `GET`s until each user's response contains a `Reservation at risk` notification with that user's reservation ID. User 1 must not receive User 2's reservation ID, User 2 must not receive User 1's, and the manager response must contain neither. Do not treat an immediate empty response as a failure.