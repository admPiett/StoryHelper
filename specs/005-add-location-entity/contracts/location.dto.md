# Data Transfer Objects (DTOs): Location Entity

**Date**: 2026-04-15  
**Branch**: `005-add-location-entity`  
**Phase**: Phase 1 - Design

---

## Overview

Data Transfer Objects (DTOs) define the structure of data exchanged between the REST API and clients. The Location feature uses several DTOs optimized for different scenarios (create, list, detail, etc.).

---

## Core DTOs

### LocationDTO (Basic - for lists and simple operations)

Lightweight DTO for LIST endpoints and basic client-side operations.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationDTO {
    private Long id;
    private String name;
    private String description;
    private String type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationDTO {
  id: number;
  name: string;
  description?: string;
  type: LocationType;
  createdAt: string; // ISO 8601
  updatedAt: string; // ISO 8601
}

export type LocationType = 'Inn' | 'House' | 'Building' | 'Farm' | 'Town' | 'City' | 'Region' | 'Country' | 'Island' | 'Mountain' | 'Landmass';
```

**Usage**: 
- GET /api/locations (list response body)
- Intermediate list view components

---

### LocationDetailDTO (Extended - for detail view)

Full DTO including relationships and associations (containment, series, books).

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationDetailDTO {
    private Long id;
    private String name;
    private String description;
    private String type;
    
    @JsonProperty("containedLocations")
    private List<LocationDTO> containedLocations; // Locations "in" this one
    
    @JsonProperty("parentLocations")
    private List<LocationDTO> parentLocations; // Locations this is "in"
    
    @JsonProperty("associatedSeries")
    private List<SeriesSummaryDTO> associatedSeries;
    
    @JsonProperty("associatedBooks")
    private List<BookSummaryDTO> associatedBooks;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationDetailDTO extends LocationDTO {
  containedLocations: LocationDTO[];
  parentLocations: LocationDTO[];
  associatedSeries: SeriesSummaryDTO[];
  associatedBooks: BookSummaryDTO[];
  isDeleted: boolean;
}

export interface SeriesSummaryDTO {
  id: number;
  title: string;
}

export interface BookSummaryDTO {
  id: number;
  title: string;
}
```

**Usage**: 
- GET /api/locations/{id} (detail response body)
- LocationDetailView component (read-only display)

---

### LocationCreateRequestDTO (Request - for POST /locations)

DTO for creating a new location (name, description, type, optional series/books).

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LocationCreateRequestDTO {
    
    @NotBlank(message = "Name is required")
    @Length(min = 1, max = 255, message = "Name must be between 1 and 255 characters")
    private String name;
    
    @Length(max = 2000, message = "Description must be at most 2000 characters")
    private String description;
    
    @NotNull(message = "Type is required")
    @Pattern(regexp = "Inn|House|Building|Farm|Town|City|Region|Country|Island|Mountain|Landmass", 
             message = "Type must be one of: Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass")
    private String type;
    
    @Size(max = 10, message = "A location can be associated with at most 10 series")
    private List<Long> seriesIds;
    
    @Size(max = 10, message = "A location can be associated with at most 10 books")
    private List<Long> bookIds;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationCreateRequest {
  name: string;
  description?: string;
  type: LocationType;
  seriesIds?: number[];
  bookIds?: number[];
}
```

**Usage**: 
- POST /api/locations request body
- LocationForm component (create mode)

---

### LocationUpdateRequestDTO (Request - for PUT /locations/{id})

DTO for updating an existing location (name, description, type). Containment and associations use separate endpoints.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LocationUpdateRequestDTO {
    
    @NotBlank(message = "Name is required")
    @Length(min = 1, max = 255, message = "Name must be between 1 and 255 characters")
    private String name;
    
    @Length(max = 2000, message = "Description must be at most 2000 characters")
    private String description;
    
    @NotNull(message = "Type is required")
    @Pattern(regexp = "Inn|House|Building|Farm|Town|City|Region|Country|Island|Mountain|Landmass", 
             message = "Type must be one of the 11 allowed values")
    private String type;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationUpdateRequest {
  name: string;
  description?: string;
  type: LocationType;
}
```

**Usage**: 
- PUT /api/locations/{id} request body
- LocationForm component (edit mode)

---

### LocationContainmentDTO (For containment relationships)

DTO representing a containment relationship ("in") between two locations.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationContainmentDTO {
    private Long id;
    
    private Long parentLocationId;
    private LocationDTO parentLocation;
    
    private Long childLocationId;
    private LocationDTO childLocation;
    
    private LocalDateTime createdAt;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationContainmentDTO {
  id: number;
  parentLocationId: number;
  parentLocation: LocationDTO;
  childLocationId: number;
  childLocation: LocationDTO;
  createdAt: string;
}
```

**Usage**: 
- POST /api/locations/{parentId}/contained/{childId} response body
- Containment list operations

---

### LocationAssociationResponseDTO (For series/book associations)

DTO for series and book association responses.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationAssociationResponseDTO {
    private Long locationId;
    private Long seriesId;  // or bookId
    private LocalDateTime createdAt;
}
```

**TypeScript (Frontend)**:

```typescript
export interface LocationAssociationResponse {
  locationId: number;
  seriesId?: number;  // for series association
  bookId?: number;    // for book association
  createdAt: string;
}
```

**Usage**: 
- POST /api/locations/{id}/series/{seriesId} response body
- POST /api/locations/{id}/books/{bookId} response body

---

### CycleCheckResponseDTO (For cycle pre-flight checks)

DTO for GET /api/locations/{parentId}/would-create-cycle responses.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CycleCheckResponseDTO {
    private Boolean wouldCreateCycle;
    private String reason; // Optional explanation if cycle detected
}
```

**TypeScript (Frontend)**:

```typescript
export interface CycleCheckResponse {
  wouldCreateCycle: boolean;
  reason?: string;
}
```

**Usage**: 
- GET /api/locations/{id}/would-create-cycle response body
- Client-side validation in LocationContainmentManager.tsx

---

### PaginatedResponseDTO<T> (Generic paginated response)

Generic wrapper for paginated list responses.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaginatedResponseDTO<T> {
    private List<T> content;
    private Integer pageNumber;
    private Integer pageSize;
    private Long totalElements;
    private Integer totalPages;
    private Boolean hasNext;
    private Boolean hasPrevious;
}
```

**TypeScript (Frontend)**:

```typescript
export interface PaginatedResponse<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}
```

**Usage**: 
- GET /api/locations response body (PaginatedResponse<LocationDTO>)
- GET /api/locations/{id}/contained response body (PaginatedResponse<LocationDTO>)

---

## Error DTOs

### ErrorResponseDTO (Standard error response)

DTO for all error responses.

**Java (Backend)**:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponseDTO {
    private String error; // Error code (e.g., "VALIDATION_FAILED", "CYCLE_DETECTED")
    private String message; // Human-readable message
    private List<FieldErrorDTO> details; // Optional field-level errors
    private LocalDateTime timestamp;
}

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FieldErrorDTO {
    private String field;
    private String message;
}
```

**TypeScript (Frontend)**:

```typescript
export interface ErrorResponse {
  error: string;
  message: string;
  details?: FieldError[];
  timestamp: string;
}

export interface FieldError {
  field: string;
  message: string;
}
```

**Usage**: All error responses (400, 404, 409, 500, etc.)

---

### DirectionalErrorDTO (For cycle detection errors)

Extension of ErrorResponseDTO with cycle-specific information.

**Java (Backend)**:

```java
@Data
@EqualsAndHashCode(callSuper = true)
public class DirectionalErrorDTO extends ErrorResponseDTO {
    private Long affectedParentId;
    private Long affectedChildId;
    private String cycleDescription;
}
```

**TypeScript (Frontend)**:

```typescript
export interface DirectionalError extends ErrorResponse {
  affectedParentId?: number;
  affectedChildId?: number;
  cycleDescription?: string;
}
```

---

## Serialization Notes

### JSON Serialization (Backend)

- LocalDateTime fields: ISO 8601 format (e.g., "2026-04-15T14:35:00Z")
- Null fields: Omitted from response (use @JsonInclude(JsonInclude.Include.NON_NULL))
- Enum types (LocationType): String representation (e.g., "City" not 0)

### TypeScript Deserialization (Frontend)

- Parse ISO 8601 strings to JavaScript Date objects on demand (or use libraries like `date-fns`)
- Validate location types against the LocationType union type
- Use strict null checks to prevent undefined field access

---

## Validation Rules (Applied in DTOs)

| Field | Rule | Validation |
|-------|------|-----------|
| name | Not empty, max 255 chars | @NotBlank, @Length |
| description | Optional, max 2000 chars | @Length |
| type | One of 11 values | @Pattern or @Enum |
| seriesIds | Array of IDs, max 10 | @Size |
| bookIds | Array of IDs, max 10 | @Size |
| parentLocationId | Must exist, not equal to childLocationId | DB FK check + application guard |
| childLocationId | Must exist, not equal to parentLocationId | DB FK check + application guard |

---

## Mapping Strategy

### Backend (Java DTO ↔ Entity Mapping)

Use MapStruct or ObjectMapper for automatic DTO ↔ Entity conversion:

```java
@Mapper(componentModel = "spring")
public interface LocationMapper {
    LocationDTO toDTO(Location entity);
    LocationDetailDTO toDetailDTO(Location entity);
    List<LocationDTO> toDTOList(List<Location> entities);
    
    Location fromCreateRequestDTO(LocationCreateRequestDTO dto);
    Location fromUpdateRequestDTO(LocationUpdateRequestDTO dto);
}
```

### Frontend (TypeScript API ↔ Component Mapping)

Use service layer to transform API responses:

```typescript
export class LocationService {
  async getLocation(id: number): Promise<LocationDetailDTO> {
    const response = await fetch(`/api/locations/${id}`);
    const data = await response.json();
    return this.parseLocationDTO(data); // Parse datetimes, etc.
  }
  
  private parseLocationDTO(data: any): LocationDTO {
    return {
      ...data,
      createdAt: new Date(data.createdAt).toISOString(),
      updatedAt: new Date(data.updatedAt).toISOString(),
    };
  }
}
```

---

## Change Log

- **2026-04-15**: Initial DTO design for Phase 1
