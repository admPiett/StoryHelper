# Data Model: Add Location Entity

**Date**: 2026-04-15  
**Branch**: `005-add-location-entity`  
**Phase**: Phase 1 - Design

## Entity-Relationship Diagram

```
┌─────────────────────────┐
│       Location          │
├─────────────────────────┤
│ id (PK)                 │
│ name (NOT NULL, STRING) │
│ description (STRING)    │
│ type (NOT NULL, ENUM)   │
│ is_deleted (BOOLEAN)    │
│ deleted_at (DATETIME)   │
│ created_at (DATETIME)   │
│ updated_at (DATETIME)   │
└─────────────────────────┘
         ▲      ▲
         │      │
         │      └──────────────────────────┐
         │                                 │
         │ parent_id                       │ child_id
         │ (FK)                            │ (FK)
┌────────┴──────────────────────────────┴────────┐
│    LocationContainment (join table)            │
├──────────────────────────────────────────────────┤
│ id (PK)                                         │
│ parent_location_id (FK→Location, NOT NULL)     │
│ child_location_id (FK→Location, NOT NULL)      │
│ created_at (DATETIME)                          │
│ updated_at (DATETIME)                          │
│ UNIQUE(parent_location_id, child_location_id)  │
│ CHECK(parent_location_id ≠ child_location_id)  │
└──────────────────────────────────────────────────┘

         ┌─────────────────────────────┐
         │       Series (existing)     │
         ├─────────────────────────────┤
         │ id (PK)                     │
         │ title                       │
         │ ...                         │
         └─────────────────────────────┘
                 ▲
                 │
                 │ series_id (FK)
    ┌────────────┴──────────────┐
    │  LocationSeries           │
    ├───────────────────────────┤
    │ id (PK)                   │
    │ location_id (FK→Location) │
    │ series_id (FK→Series)     │
    │ created_at (DATETIME)     │
    │ updated_at (DATETIME)     │
    │ UNIQUE(location, series)  │
    └───────────────────────────┘

         ┌─────────────────────────────┐
         │       Book (existing)       │
         ├─────────────────────────────┤
         │ id (PK)                     │
         │ title                       │
         │ ...                         │
         └─────────────────────────────┘
                 ▲
                 │
                 │ book_id (FK)
    ┌────────────┴──────────────┐
    │  LocationBook             │
    ├───────────────────────────┤
    │ id (PK)                   │
    │ location_id (FK→Location) │
    │ book_id (FK→Book)         │
    │ created_at (DATETIME)     │
    │ updated_at (DATETIME)     │
    │ UNIQUE(location, book)    │
    └───────────────────────────┘
```

---

## Table Definitions

### Location

Core entity representing a named place in the fictional world.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| id | BIGSERIAL | PRIMARY KEY | Auto-generated |
| name | VARCHAR(255) | NOT NULL | Name of the location (e.g., "Winterfell", "The North") |
| description | TEXT | NULL | Optional detailed description of the location |
| type | VARCHAR(50) | NOT NULL, CHECK in (Inn, House, Building, Farm, Town, City, Region, Country, Island, Mountain, Landmass) | Categorization of location type |
| is_deleted | BOOLEAN | DEFAULT FALSE | Soft delete flag |
| deleted_at | TIMESTAMP | NULL | Soft delete timestamp |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Record creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP ON UPDATE | Record last update time |

**Indexes**:
- `idx_location_is_deleted` on (is_deleted) for soft delete filtering
- `idx_location_type` on (type) for type-based queries

**Constraints**:
- CHECK: `LENGTH(name) > 0` (name not empty)

---

### LocationContainment

Self-referencing many-to-many relationship representing spatial containment ("in" relationships).

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| id | BIGSERIAL | PRIMARY KEY | Auto-generated |
| parent_location_id | BIGINT | NOT NULL, FK→Location(id), ON DELETE CASCADE | Parent location (contains this child) |
| child_location_id | BIGINT | NOT NULL, FK→Location(id), ON DELETE CASCADE | Child location (is contained in parent) |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Relationship creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP ON UPDATE | Relationship last update time |

**Indexes**:
- `idx_lc_parent` on (parent_location_id) for finding all children of a parent
- `idx_lc_child` on (child_location_id) for finding all parents of a child
- `idx_lc_unique` on (parent_location_id, child_location_id) for duplicate prevention

**Constraints**:
- UNIQUE: `(parent_location_id, child_location_id)` prevents duplicate relationships
- CHECK: `parent_location_id ≠ child_location_id` prevents self-links (database-level safety)
- Triggers: Before INSERT, call application cycle-detection service (or PostgreSQL recursive CTE in trigger)

**Cascade Behavior**:
- When parent Location is deleted: orphan the relationship (set parent_location_id to NULL, or soft-delete this record)
- Per spec assumption: Deleting a location breaks relationships; does not cascade-delete other locations

---

### LocationSeries

Join table for many-to-many relationship between Location and Series.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| id | BIGSERIAL | PRIMARY KEY | Auto-generated |
| location_id | BIGINT | NOT NULL, FK→Location(id), ON DELETE CASCADE | Location in this association |
| series_id | BIGINT | NOT NULL, FK→Series(id), ON DELETE CASCADE | Series in this association |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Association creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP ON UPDATE | Association last update time |

**Indexes**:
- `idx_ls_location` on (location_id) for finding series associated with a location
- `idx_ls_series` on (series_id) for finding locations in a series
- `idx_ls_unique` on (location_id, series_id) for duplicate prevention

**Constraints**:
- UNIQUE: `(location_id, series_id)` prevents duplicate associations

---

### LocationBook

Join table for many-to-many relationship between Location and Book.

| Column | Type | Constraints | Notes |
|--------|------|-------------|-------|
| id | BIGSERIAL | PRIMARY KEY | Auto-generated |
| location_id | BIGINT | NOT NULL, FK→Location(id), ON DELETE CASCADE | Location in this association |
| book_id | BIGINT | NOT NULL, FK→Book(id), ON DELETE CASCADE | Book in this association |
| created_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP | Association creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT CURRENT_TIMESTAMP ON UPDATE | Association last update time |

**Indexes**:
- `idx_lb_location` on (location_id) for finding books associated with a location
- `idx_lb_book` on (book_id) for finding locations in a book
- `idx_lb_unique` on (location_id, book_id) for duplicate prevention

**Constraints**:
- UNIQUE: `(location_id, book_id)` prevents duplicate associations

---

## Query Patterns

### Find all locations in a series (scoped list, FR-11a)

```sql
SELECT l.* FROM location l
JOIN location_series ls ON l.id = ls.location_id
WHERE ls.series_id = ? AND l.is_deleted = FALSE
ORDER BY l.name ASC
LIMIT 20 OFFSET ?;
```

### Find all direct children of a location (FR-08, SC-03)

```sql
SELECT l.* FROM location l
JOIN location_containment lc ON l.id = lc.child_location_id
WHERE lc.parent_location_id = ? AND l.is_deleted = FALSE
ORDER BY l.name ASC
LIMIT 50 OFFSET ?;
```

### Find all parents (ancestors) of a location

```sql
WITH RECURSIVE ancestors AS (
  SELECT * FROM location_containment WHERE child_location_id = ?
  UNION ALL
  SELECT lc.* FROM location_containment lc
  JOIN ancestors a ON a.parent_location_id = lc.child_location_id
)
SELECT l.* FROM location l
JOIN ancestors a ON l.id = a.parent_location_id
WHERE l.is_deleted = FALSE;
```

### Cycle detection: Find all descendants of a location (FR-13/14)

```sql
WITH RECURSIVE descendants AS (
  SELECT * FROM location_containment WHERE parent_location_id = ?
  UNION ALL
  SELECT lc.* FROM location_containment lc
  JOIN descendants d ON d.child_location_id = lc.parent_location_id
)
SELECT DISTINCT child_location_id FROM descendants;
```

If `newChildId` exists in descendants, reject the link (would create a cycle).

### Check name uniqueness within series scope (FR-003a, R3)

```sql
SELECT COUNT(*) FROM location l
WHERE l.name = ? 
  AND l.is_deleted = FALSE
  AND (
    (? IS NOT NULL AND EXISTS(SELECT 1 FROM location_series ls WHERE ls.location_id = l.id AND ls.series_id = ?))
    OR
    (? IS NOT NULL AND EXISTS(SELECT 1 FROM location_book lb WHERE lb.location_id = l.id AND lb.book_id = ?))
    OR
    (? IS NULL AND NOT EXISTS(SELECT 1 FROM location_series ls WHERE ls.location_id = l.id) AND NOT EXISTS(SELECT 1 FROM location_book lb WHERE lb.location_id = l.id))
  );
```

---

## Soft Delete Strategy

All tables (Location, LocationContainment, LocationSeries, LocationBook) support soft deletes:

- Deleted records remain in database with `is_deleted = TRUE` and `deleted_at = CURRENT_TIMESTAMP`
- All queries filter by `is_deleted = FALSE` (application responsibility)
- Hard delete (physical removal) only on admin request or after retention policy (e.g., 90 days)
- Cascade on relationship tables: When Location is deleted, its associations remain softly deleted but queries exclude them

---

## Concurrent Access & Locking

- Use optimistic locking via `updated_at` versioning for conflict detection (standard Spring Data @Version pattern)
- Reactive (R2DBC) stack uses connection pooling; no explicit session handling needed
- For cycle detection: Perform DFS check in application transaction; accept race condition (user receives "cycle prevented" error on retry if created by concurrent session)

---

## Data Retention & Archival

- No archive tables in Phase 1; soft deletes sufficient for audit trail
- Future: Consider event sourcing or temporal tables for full history reconstruction
- Manual cleanup: Admin endpoint to hard-delete records older than 90 days (out of scope for Phase 1)

---

## Validation Rules (Application Layer)

| Rule | Scope | Enforcement |
|------|-------|-------------|
| Non-empty name | Location | NOT NULL check + application trimming |
| Type in enum | Location | CHECK constraint + DTO validation |
| Name unique per series/book scope | Location | Application validator before INSERT/UPDATE |
| No self-links | LocationContainment | CHECK constraint + application guard |
| No cycles | LocationContainment | Application DFS before INSERT |
| Unique relationships | LocationContainment, LocationSeries, LocationBook | UNIQUE constraint |

---

## Migration Path (Flyway/Liquibase)

Upon implementation, create 4 new migration files:

1. `V00X__create_location_table.sql` — Location table + indexes
2. `V00X__create_location_containment_table.sql` — LocationContainment table + indexes + constraints
3. `V00X__create_location_series_table.sql` — LocationSeries table + indexes
4. `V00X__create_location_book_table.sql` — LocationBook table + indexes

---

## Estimated Storage Footprint

Assume 1,000 locations per active series:
- Location table: ~1,000 rows × ~200 bytes = 200 KB
- LocationContainment table: ~2,000 relationships × ~50 bytes = 100 KB
- LocationSeries: ~1,500 associations × ~30 bytes = 45 KB
- LocationBook: ~3,000 associations × ~30 bytes = 90 KB

**Total per series: ~435 KB** (negligible at scale; no indexing or archival strategy needed until >10M locations)
