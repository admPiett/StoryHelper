# REST API Contract: Location Entity

**Date**: 2026-04-15  
**Branch**: `005-add-location-entity`  
**Phase**: Phase 1 - Design  
**Base URL**: `/api`  
**Content-Type**: `application/json`

---

## Overview

REST API for managing Locations in the StoryHelper story bible. The Location resource represents a place in the fictional world with optional containment relationships to other locations and optional associations with Series and Books.

---

## Resource: Location

### List Locations (GET /locations)

Retrieve a paginated list of locations. When accessed in a series or book context, results are automatically scoped.

**Request**:

```http
GET /api/locations?page=0&size=20&seriesId=1&bookId=2&type=City HTTP/1.1
Content-Type: application/json
```

**Query Parameters**:

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| page | Integer | No (default: 0) | Page number (0-indexed) |
| size | Integer | No (default: 20) | Page size (max: 100) |
| seriesId | Long | No | Filter by series ID (scopes to series context) |
| bookId | Long | No | Filter by book ID (scopes to book context) |
| type | String | No | Filter by location type (e.g., "City", "House") |
| search | String | No | Free-text search on name and description |

**Response (200 OK)**:

```json
{
  "content": [
    {
      "id": 1,
      "name": "Winterfell",
      "description": "The castle of House Stark",
      "type": "House",
      "seriesIds": [1],
      "bookIds": [1, 2],
      "createdAt": "2026-04-01T10:00:00Z",
      "updatedAt": "2026-04-15T14:30:00Z"
    }
  ],
  "pageNumber": 0,
  "pageSize": 20,
  "totalElements": 42,
  "totalPages": 3,
  "hasNext": true,
  "hasPrevious": false
}
```

**Response (400 Bad Request)**:

```json
{
  "error": "INVALID_PAGE_SIZE",
  "message": "Page size must be between 1 and 100",
  "timestamp": "2026-04-15T14:35:00Z"
}
```

---

### Get Location (GET /locations/{id})

Retrieve a single location with full details, including all containment relationships and associations.

**Request**:

```http
GET /api/locations/1 HTTP/1.1
Content-Type: application/json
```

**Path Parameters**:

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| id | Long | Yes | Location ID |

**Response (200 OK)**:

```json
{
  "id": 1,
  "name": "Winterfell",
  "description": "The castle of House Stark, perched on a hill in the northern lands.",
  "type": "House",
  "containedLocations": [
    {
      "id": 5,
      "name": "Great Hall",
      "type": "Building",
      "description": null
    },
    {
      "id": 6,
      "name": "Godswood",
      "type": "Building",
      "description": "Sacred forest shrine"
    }
  ],
  "parentLocations": [
    {
      "id": 2,
      "name": "The North",
      "type": "Region",
      "description": null
    }
  ],
  "associatedSeries": [
    {
      "id": 1,
      "title": "A Song of Ice and Fire"
    }
  ],
  "associatedBooks": [
    {
      "id": 1,
      "title": "A Game of Thrones"
    },
    {
      "id": 2,
      "title": "A Clash of Kings"
    }
  ],
  "createdAt": "2026-04-01T10:00:00Z",
  "updatedAt": "2026-04-15T14:30:00Z",
  "isDeleted": false
}
```

**Response (404 Not Found)**:

```json
{
  "error": "LOCATION_NOT_FOUND",
  "message": "Location with ID 999 not found",
  "timestamp": "2026-04-15T14:35:00Z"
}
```

---

### Create Location (POST /locations)

Create a new location. Name, description, and type are provided. Optional series and book associations can be set immediately or added later.

**Request**:

```http
POST /api/locations HTTP/1.1
Content-Type: application/json

{
  "name": "King's Landing",
  "description": "The capital city of the Seven Kingdoms",
  "type": "City",
  "seriesIds": [1],
  "bookIds": [1, 2, 3]
}
```

**Request Body Schema**:

| Field | Type | Required | Constraints | Description |
|-------|------|----------|-------------|-------------|
| name | String | Yes | Not empty, max 255 chars, unique within series/book scope | Location name |
| description | String | No | Max 2000 chars | Detailed description |
| type | String | Yes | Must be one of: Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass | Location type |
| seriesIds | Array<Long> | No | Each ID must exist | Associated series (0 or more) |
| bookIds | Array<Long> | No | Each ID must exist | Associated books (0 or more) |

**Response (201 Created)**:

```json
{
  "id": 7,
  "name": "King's Landing",
  "description": "The capital city of the Seven Kingdoms",
  "type": "City",
  "containedLocations": [],
  "parentLocations": [],
  "associatedSeries": [
    {
      "id": 1,
      "title": "A Song of Ice and Fire"
    }
  ],
  "associatedBooks": [
    {
      "id": 1,
      "title": "A Game of Thrones"
    },
    {
      "id": 2,
      "title": "A Clash of Kings"
    },
    {
      "id": 3,
      "title": "A Storm of Swords"
    }
  ],
  "createdAt": "2026-04-15T14:40:00Z",
  "updatedAt": "2026-04-15T14:40:00Z",
  "isDeleted": false
}
```

Header: `Location: /api/locations/7`

**Response (400 Bad Request - Validation Error)**:

```json
{
  "error": "VALIDATION_FAILED",
  "message": "Name is required",
  "details": [
    {
      "field": "name",
      "message": "must not be empty"
    }
  ],
  "timestamp": "2026-04-15T14:40:00Z"
}
```

**Response (409 Conflict - Name Uniqueness Violation)**:

```json
{
  "error": "NAME_NOT_UNIQUE",
  "message": "Location name 'Winterfell' already exists in Series 'A Song of Ice and Fire'",
  "timestamp": "2026-04-15T14:40:00Z"
}
```

---

### Update Location (PUT /locations/{id})

Update location name, description, and/or type. Containment and association changes use separate endpoints.

**Request**:

```http
PUT /api/locations/1 HTTP/1.1
Content-Type: application/json

{
  "name": "Winterfell (updated)",
  "description": "Updated description",
  "type": "House"
}
```

**Request Body Schema** (same as POST, but all fields optional except name must still pass uniqueness if changed):

**Response (200 OK)**:

```json
{
  "id": 1,
  "name": "Winterfell (updated)",
  "description": "Updated description",
  "type": "House",
  "containedLocations": [...],
  "parentLocations": [...],
  "associatedSeries": [...],
  "associatedBooks": [...],
  "createdAt": "2026-04-01T10:00:00Z",
  "updatedAt": "2026-04-15T14:45:00Z",
  "isDeleted": false
}
```

**Response (404 Not Found)**:

```json
{
  "error": "LOCATION_NOT_FOUND",
  "message": "Location with ID 999 not found",
  "timestamp": "2026-04-15T14:45:00Z"
}
```

**Response (409 Conflict - Name Uniqueness Violation on Update)**:

```json
{
  "error": "NAME_NOT_UNIQUE",
  "message": "Location name 'King's Landing' already exists in Series 'A Song of Ice and Fire'",
  "timestamp": "2026-04-15T14:45:00Z"
}
```

---

### Delete Location (DELETE /locations/{id})

Soft-delete a location. The location and its containment relationships are marked as deleted but remain in the database.

**Request**:

```http
DELETE /api/locations/1 HTTP/1.1
Content-Type: application/json
```

**Response (204 No Content)**:

```
(Empty body)
```

**Note**: If the location has active containment relationships, the response includes a warning:

```json
{
  "message": "Location deleted successfully",
  "warning": "This location had 3 containment relationships which are now orphaned. You may need to reassign child locations to a new parent.",
  "orphanedChildCount": 3,
  "timestamp": "2026-04-15T14:50:00Z"
}
```

**Response (404 Not Found)**:

```json
{
  "error": "LOCATION_NOT_FOUND",
  "message": "Location with ID 999 not found",
  "timestamp": "2026-04-15T14:50:00Z"
}
```

---

## Resource: Containment Relationships

### List Contained Locations (GET /locations/{id}/contained)

Retrieve all locations directly contained within a given location (direct children only, not transitive descendants).

**Request**:

```http
GET /api/locations/1/contained?page=0&size=50 HTTP/1.1
Content-Type: application/json
```

**Query Parameters**: Same as list locations (page, size, search, etc.)

**Response (200 OK)**:

```json
{
  "content": [
    {
      "id": 5,
      "name": "Great Hall",
      "description": null,
      "type": "Building",
      "createdAt": "2026-04-05T10:00:00Z"
    },
    {
      "id": 6,
      "name": "Godswood",
      "description": "Sacred forest shrine",
      "type": "Building",
      "createdAt": "2026-04-06T10:00:00Z"
    }
  ],
  "pageNumber": 0,
  "pageSize": 50,
  "totalElements": 2,
  "totalPages": 1,
  "hasNext": false,
  "hasPrevious": false
}
```

---

### Add Containment Relationship (POST /locations/{parentId}/contained/{childId})

Add a containment relationship (child is "in" parent). Validates acyclic graph and prevents self-links and duplicates.

**Request**:

```http
POST /api/locations/2/contained/1 HTTP/1.1
Content-Type: application/json
```

**Path Parameters**:

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| parentId | Long | Yes | Parent location ID |
| childId | Long | Yes | Child location ID |

**Response (201 Created)**:

```json
{
  "id": 10,
  "parentLocationId": 2,
  "childLocationId": 1,
  "parentLocation": {
    "id": 2,
    "name": "The North",
    "type": "Region"
  },
  "childLocation": {
    "id": 1,
    "name": "Winterfell",
    "type": "House"
  },
  "createdAt": "2026-04-15T14:55:00Z"
}
```

Header: `Location: /api/locations/2/contained/1`

**Response (400 Bad Request - Self-Link)**:

```json
{
  "error": "SELF_LINK_NOT_ALLOWED",
  "message": "A location cannot be contained within itself",
  "timestamp": "2026-04-15T14:55:00Z"
}
```

**Response (409 Conflict - Cycle Detection)**:

```json
{
  "error": "CYCLE_DETECTED",
  "message": "Adding this relationship would create a cycle: Child (ID 2) is already an ancestor of Parent (ID 1)",
  "timestamp": "2026-04-15T14:55:00Z"
}
```

**Response (409 Conflict - Relationship Already Exists)**:

```json
{
  "error": "RELATIONSHIP_EXISTS",
  "message": "Location 1 is already contained in Location 2",
  "timestamp": "2026-04-15T14:55:00Z"
}
```

**Response (404 Not Found)**:

```json
{
  "error": "LOCATION_NOT_FOUND",
  "message": "Parent location with ID 999 not found",
  "timestamp": "2026-04-15T14:55:00Z"
}
```

---

### Check Would Create Cycle (GET /locations/{parentId}/would-create-cycle)

Pre-flight check: determine if adding a child would create a cycle (for client-side validation).

**Request**:

```http
GET /api/locations/1/would-create-cycle?childId=2 HTTP/1.1
Content-Type: application/json
```

**Query Parameters**:

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| childId | Long | Yes | Proposed child location ID |

**Response (200 OK - No Cycle)**:

```json
{
  "wouldCreateCycle": false
}
```

**Response (200 OK - Would Create Cycle)**:

```json
{
  "wouldCreateCycle": true,
  "reason": "Child (ID 2) is an ancestor of Parent (ID 1), creating a cycle"
}
```

---

### Remove Containment Relationship (DELETE /locations/{parentId}/contained/{childId})

Remove a containment relationship (child is no longer "in" parent).

**Request**:

```http
DELETE /api/locations/2/contained/1 HTTP/1.1
Content-Type: application/json
```

**Response (204 No Content)**:

```
(Empty body)
```

**Response (404 Not Found)**:

```json
{
  "error": "RELATIONSHIP_NOT_FOUND",
  "message": "No containment relationship found where Location 1 is in Location 2",
  "timestamp": "2026-04-15T15:00:00Z"
}
```

---

## Resource: Series Association

### Associate Location with Series (POST /locations/{id}/series/{seriesId})

Add a location to a series.

**Request**:

```http
POST /api/locations/1/series/1 HTTP/1.1
Content-Type: application/json
```

**Path Parameters**:

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| id | Long | Yes | Location ID |
| seriesId | Long | Yes | Series ID to associate |

**Response (201 Created)**:

```json
{
  "locationId": 1,
  "seriesId": 1,
  "createdAt": "2026-04-15T15:05:00Z"
}
```

**Response (409 Conflict - Duplicate Association)**:

```json
{
  "error": "ASSOCIATION_EXISTS",
  "message": "Location 1 is already associated with Series 1",
  "timestamp": "2026-04-15T15:05:00Z"
}
```

---

### Remove Series Association (DELETE /locations/{id}/series/{seriesId})

Remove a location from a series.

**Request**:

```http
DELETE /api/locations/1/series/1 HTTP/1.1
Content-Type: application/json
```

**Response (204 No Content)**:

```
(Empty body)
```

---

## Resource: Book Association

### Associate Location with Book (POST /locations/{id}/books/{bookId})

Add a location to a book.

**Request**:

```http
POST /api/locations/1/books/1 HTTP/1.1
Content-Type: application/json
```

**Response (201 Created)**:

Same structure as series association, but with `bookId`.

---

### Remove Book Association (DELETE /locations/{id}/books/{bookId})

Remove a location from a book.

**Request**:

```http
DELETE /api/locations/1/books/1 HTTP/1.1
Content-Type: application/json
```

**Response (204 No Content)**:

---

## Error Response Format

All error responses follow this structure:

```json
{
  "error": "ERROR_CODE_IN_SNAKE_CASE",
  "message": "Human-readable error message",
  "details": [
    {
      "field": "fieldName",
      "message": "field-specific error message"
    }
  ],
  "timestamp": "2026-04-15T15:10:00Z"
}
```

Common HTTP Status Codes:

| Code | Meaning | Example |
|------|---------|---------|
| 200 | OK | Successful GET/PUT |
| 201 | Created | Successful POST |
| 204 | No Content | Successful DELETE |
| 400 | Bad Request | Validation error, invalid input |
| 404 | Not Found | Resource doesn't exist |
| 409 | Conflict | Uniqueness violation, cycle detected, self-link |
| 500 | Internal Server Error | Server error |

---

## Rate Limiting & Pagination Defaults

- **Default page size**: 20
- **Maximum page size**: 100
- **Default containment page size**: 50
- **Rate limiting**: Not specified in Phase 1 (deferred to Phase 2 if needed)

---

## Versioning

API is versioned implicitly via path (`/api/locations`). Breaking changes will move to `/api/v2/locations`.

---

## CORS & Authentication

- CORS: All origins allowed initially (configurable in Phase 2)
- Authentication: Not specified in Phase 1 (StoryHelper assumes single-author for now; multi-user auth deferred)
