# Quick Start Guide: Location Entity Implementation

**Date**: 2026-04-15  
**Branch**: `005-add-location-entity`  
**Status**: Implemented and validated

---

## 1. Run Locally

### Backend

```bash
cd backend
mvn spring-boot:run
```

Backend base URL: `http://localhost:8080/api`

### Frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend URL: `http://localhost:5173`

---

## 2. Validate User Story 1 (CRUD)

1. Open `http://localhost:5173/locations`.
2. Click **New Location** and create a location with:
   - Name: `Old Harbor`
   - Type: `Town`
3. Confirm the new location appears in the list and detail panel.
4. Edit the location and change the description.
5. Create another location with the same name in the same scope and confirm duplicate validation appears.
6. Delete one location and confirm it disappears from the list.

---

## 3. Validate User Story 2 (Containment)

1. Create two or more locations (for example `King's Keep`, `North Wing`, `War Room`).
2. Select parent location `King's Keep`.
3. In **Contained Locations**, add `North Wing`.
4. Confirm the detail pane shows:
   - `North Wing` under **Contained Locations** for `King's Keep`
   - `King's Keep` under **Inside** for `North Wing`
5. Try adding a self-link (same parent/child) and confirm it is blocked.
6. Create a cycle attempt (A contains B, then try B contains A) and confirm cycle preflight rejection.
7. Remove containment from either side and confirm both parent/child sections refresh.

---

## 4. Validate User Story 3 (Series/Book Associations)

1. Select a location detail.
2. In **Series**, add an available series association.
3. In **Books**, pick a series and add a book association.
4. Confirm both associations appear in the detail pane.
5. Remove one series and one book association and confirm they are removed.
6. Open locations from:
   - Global (`/locations`)
   - Series context (`/locations?seriesId={id}`)
   - Book context (`/locations?bookId={id}`)
7. Confirm scoped screens show associated entries while orphaned locations remain discoverable globally.

---

## 5. API Smoke Checks

Use these sample checks against `http://localhost:8080/api`:

```bash
# Create
curl -X POST http://localhost:8080/api/locations \
  -H "Content-Type: application/json" \
  -d '{"name":"Old Harbor","type":"Town","description":"Port district"}'

# List
curl "http://localhost:8080/api/locations?page=0&size=20"

# Add containment (parent 1 contains child 2)
curl -X POST http://localhost:8080/api/locations/1/contained/2

# Cycle preflight
curl "http://localhost:8080/api/locations/2/would-create-cycle?childId=1"

# Associate series and book
curl -X POST http://localhost:8080/api/locations/1/series/1
curl -X POST http://localhost:8080/api/locations/1/books/1
```

---

## 6. Regression Results (Captured)

- Backend compile: `mvn -q -DskipTests compile` PASS
- Backend tests: `mvn test` PASS
  - 30 tests run, 0 failures, 0 errors
- Frontend build: `npm run build` PASS
- Frontend tests: `npm run test` PASS
  - 9 files passed, 13 tests passed

Non-blocking note:
- Vite reports a large-chunk warning during build (`>500 kB`), but build output is successful.
    Mono<Location> findById(Long id);
    
    @Query("SELECT COUNT(*) FROM location WHERE name = ?0 AND is_deleted = false")
    Mono<Long> countByName(String name);
}
```

### Step 3: Create Services (Business Logic)

**File**: `backend/src/main/java/com/storyhelper/service/LocationService.java`

```java
package com.storyhelper.service;

import com.storyhelper.model.Location;
import com.storyhelper.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class LocationService {
    private final LocationRepository locationRepository;
    
    public Mono<Location> createLocation(Location location) {
        location.setCreatedAt(LocalDateTime.now());
        location.setUpdatedAt(LocalDateTime.now());
        return locationRepository.save(location);
    }
    
    public Mono<Location> updateLocation(Long id, Location locationUpdate) {
        return locationRepository.findById(id)
            .flatMap(existing -> {
                existing.setName(locationUpdate.getName());
                existing.setDescription(locationUpdate.getDescription());
                existing.setType(locationUpdate.getType());
                existing.setUpdatedAt(LocalDateTime.now());
                return locationRepository.save(existing);
            });
    }
    
    public Mono<Void> deleteLocation(Long id) {
        return locationRepository.findById(id)
            .flatMap(location -> {
                location.setIsDeleted(true);
                location.setDeletedAt(LocalDateTime.now());
                return locationRepository.save(location);
            })
            .then();
    }
    
    public Mono<Location> getLocationById(Long id) {
        return locationRepository.findById(id);
    }
    
    public Flux<Location> getAllLocations(Pageable pageable) {
        return locationRepository.findAllActive(pageable);
    }
}
```

### Step 4: Create REST Controller

**File**: `backend/src/main/java/com/storyhelper/controller/LocationController.java`

```java
package com.storyhelper.controller;

import com.storyhelper.dto.LocationDTO;
import com.storyhelper.model.Location;
import com.storyhelper.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
public class LocationController {
    
    private final LocationService locationService;
    
    @GetMapping
    public Flux<LocationDTO> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return locationService.getAllLocations(PageRequest.of(page, size))
            .map(this::toDTO);
    }
    
    @GetMapping("/{id}")
    public Mono<ResponseEntity<LocationDTO>> get(@PathVariable Long id) {
        return locationService.getLocationById(id)
            .map(location -> ResponseEntity.ok(toDTO(location)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public Mono<ResponseEntity<LocationDTO>> create(@RequestBody LocationDTO dto) {
        Location location = Location.builder()
            .name(dto.getName())
            .description(dto.getDescription())
            .type(dto.getType())
            .build();
        return locationService.createLocation(location)
            .map(saved -> ResponseEntity.status(HttpStatus.CREATED).body(toDTO(saved)));
    }
    
    @PutMapping("/{id}")
    public Mono<ResponseEntity<LocationDTO>> update(
        @PathVariable Long id,
        @RequestBody LocationDTO dto
    ) {
        // Convert dto to Location, call updateLocation
        // ... (implementation similar to create)
        return Mono.empty();
    }
    
    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return locationService.deleteLocation(id)
            .then(Mono.just(ResponseEntity.noContent().build()))
            .onErrorReturn(ResponseEntity.notFound().build());
    }
    
    private LocationDTO toDTO(Location location) {
        return LocationDTO.builder()
            .id(location.getId())
            .name(location.getName())
            .description(location.getDescription())
            .type(location.getType())
            .createdAt(location.getCreatedAt())
            .updatedAt(location.getUpdatedAt())
            .build();
    }
}
```

**Test the backend**:
```bash
curl -X POST http://localhost:8080/api/locations \
  -H "Content-Type: application/json" \
  -d '{"name": "Winterfell", "type": "House", "description": "The seat of House Stark"}'
```

---

## 5. Frontend Implementation (Phase 1 - Core CRUD)

### Step 1: Set Up API Service

**File**: `frontend/src/lib/locationService.ts`

```typescript
import { LocationDTO, LocationDetailDTO } from '../types/location';

export const locationService = {
  async listLocations(page = 0, size = 20): Promise<LocationDTO[]> {
    const response = await fetch(`/api/locations?page=${page}&size=${size}`);
    if (!response.ok) throw new Error('Failed to fetch locations');
    const data = await response.json();
    return data.content;
  },
  
  async getLocation(id: number): Promise<LocationDetailDTO> {
    const response = await fetch(`/api/locations/${id}`);
    if (!response.ok) throw new Error('Location not found');
    return response.json();
  },
  
  async createLocation(location: Omit<LocationDTO, 'id'>): Promise<LocationDTO> {
    const response = await fetch('/api/locations', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(location),
    });
    if (!response.ok) throw new Error('Failed to create location');
    return response.json();
  },
  
  async updateLocation(id: number, location: Partial<LocationDTO>): Promise<LocationDTO> {
    const response = await fetch(`/api/locations/${id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(location),
    });
    if (!response.ok) throw new Error('Failed to update location');
    return response.json();
  },
  
  async deleteLocation(id: number): Promise<void> {
    const response = await fetch(`/api/locations/${id}`, { method: 'DELETE' });
    if (!response.ok) throw new Error('Failed to delete location');
  },
};
```

### Step 2: Define Types

**File**: `frontend/src/types/location.ts`

```typescript
export type LocationType = 'Inn' | 'House' | 'Building' | 'Farm' | 'Town' | 'City' | 'Region' | 'Country' | 'Island' | 'Mountain' | 'Landmass';

export interface LocationDTO {
  id: number;
  name: string;
  description?: string;
  type: LocationType;
  createdAt: string;
  updatedAt: string;
}

export interface LocationDetailDTO extends LocationDTO {
  containedLocations: LocationDTO[];
  parentLocations: LocationDTO[];
  associatedSeries: { id: number; title: string }[];
  associatedBooks: { id: number; title: string }[];
  isDeleted: boolean;
}
```

### Step 3: Create LocationForm Component

**File**: `frontend/src/components/LocationForm.tsx`

```typescript
import { useForm } from 'react-hook-form';
import { Form, FormControl, FormField, FormItem, FormLabel, FormMessage } from '@/components/ui/form';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { LocationDTO, LocationType } from '../types/location';

const LOCATION_TYPES: LocationType[] = [
  'Inn', 'House', 'Building', 'Farm', 'Town', 'City', 'Region', 'Country', 'Island', 'Mountain', 'Landmass'
];

export function LocationForm({ onSubmit }: { onSubmit: (data: Partial<LocationDTO>) => void }) {
  const form = useForm<Partial<LocationDTO>>({
    defaultValues: { name: '', description: '', type: 'Town' as LocationType },
  });

  return (
    <Form {...form}>
      <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4">
        <FormField
          control={form.control}
          name="name"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Location Name *</FormLabel>
              <FormControl>
                <Input placeholder="e.g., Winterfell" {...field} />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        
        <FormField
          control={form.control}
          name="description"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Description</FormLabel>
              <FormControl>
                <Textarea placeholder="Optional description..." {...field} />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        
        <FormField
          control={form.control}
          name="type"
          render={({ field }) => (
            <FormItem>
              <FormLabel>Type *</FormLabel>
              <Select value={field.value} onValueChange={field.onChange}>
                <FormControl>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                </FormControl>
                <SelectContent>
                  {LOCATION_TYPES.map((type) => (
                    <SelectItem key={type} value={type}>{type}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <FormMessage />
            </FormItem>
          )}
        />
        
        <Button type="submit" className="w-full">Save Location</Button>
      </form>
    </Form>
  );
}
```

### Step 4: Create LocationPage Component

**File**: `frontend/src/pages/LocationPage.tsx`

```typescript
import { useEffect, useState } from 'react';
import { LocationForm } from '../components/LocationForm';
import { locationService } from '../lib/locationService';
import { LocationDTO } from '../types/location';

export function LocationPage() {
  const [locations, setLocations] = useState<LocationDTO[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    loadLocations();
  }, []);

  const loadLocations = async () => {
    setLoading(true);
    try {
      const data = await locationService.listLocations();
      setLocations(data);
    } catch (error) {
      console.error('Failed to load locations:', error);
    } finally {
      setLoading(false);
    }
  };

  const handleCreate = async (data: Partial<LocationDTO>) => {
    try {
      const created = await locationService.createLocation(data as any);
      setLocations([...locations, created]);
    } catch (error) {
      console.error('Failed to create location:', error);
    }
  };

  return (
    <div className="container mx-auto p-4">
      <h1 className="text-3xl font-bold mb-6">Locations</h1>
      
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="md:col-span-1">
          <div className="bg-white p-4 rounded-lg shadow">
            <h2 className="font-semibold mb-4">Create Location</h2>
            <LocationForm onSubmit={handleCreate} />
          </div>
        </div>
        
        <div className="md:col-span-2">
          <div className="bg-white p-4 rounded-lg shadow">
            <h2 className="font-semibold mb-4">All Locations</h2>
            {loading ? (
              <p>Loading...</p>
            ) : locations.length === 0 ? (
              <p className="text-gray-500">No locations yet. Create one to get started!</p>
            ) : (
              <ul className="space-y-2">
                {locations.map((loc) => (
                  <li key={loc.id} className="p-2 border rounded hover:bg-gray-50">
                    <div className="font-semibold">{loc.name}</div>
                    <div className="text-sm text-gray-600">{loc.type}</div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
```

**Test the frontend**:
```bash
npm run dev
# Navigate to http://localhost:5173
```

---

## 6. Testing

### Backend Unit Tests (JUnit 5)

**File**: `backend/src/test/java/com/storyhelper/service/LocationServiceTests.java`

```java
@SpringBootTest
@ActiveProfiles("test")
class LocationServiceTests {
    @MockBean private LocationRepository locationRepository;
    @Autowired private LocationService locationService;
    
    @Test
    void testCreateLocation() {
        Location location = Location.builder().name("Test").type("Town").build();
        when(locationRepository.save(any())).thenReturn(Mono.just(location));
        
        Mono<Location> result = locationService.createLocation(location);
        StepVerifier.create(result)
            .assertNext(l -> assertEquals("Test", l.getName()))
            .verifyComplete();
    }
}
```

### Frontend Component Tests (Vitest)

**File**: `frontend/src/components/LocationForm.test.tsx`

```typescript
import { render, screen, userEvent } from '@testing-library/react';
import { LocationForm } from './LocationForm';

describe('LocationForm', () => {
  it('renders form fields', () => {
    const mockSubmit = vi.fn();
    render(<LocationForm onSubmit={mockSubmit} />);
    
    expect(screen.getByLabelText('Location Name *')).toBeInTheDocument();
    expect(screen.getByLabelText('Type *')).toBeInTheDocument();
  });
  
  it('calls onSubmit with form data', async () => {
    const mockSubmit = vi.fn();
    const user = userEvent.setup();
    render(<LocationForm onSubmit={mockSubmit} />);
    
    await user.type(screen.getByLabelText('Location Name *'), 'Winterfell');
    await user.click(screen.getByRole('button', { name: /save/i }));
    
    expect(mockSubmit).toHaveBeenCalledWith(expect.objectContaining({ name: 'Winterfell' }));
  });
});
```

---

## 7. Next Steps (P2 - Containment)

After P1 is complete and tested:

1. Implement `LocationContainmentService` with DFS cycle detection
2. Create `LocationContainmentRepository` and R2DBC queries
3. Add endpoints for managing "in" relationships
4. Implement `LocationContainmentManager.tsx` UI component
5. Add cycle detection validation in forms

See `tasks.md` (generated by `/speckit.tasks`) for detailed task breakdown.

---

## 8. Reference Documentation

- [Feature Specification](../spec.md)
- [Data Model](../data-model.md)
- [API Contract](contracts/location.api.md)
- [DTOs](contracts/location.dto.md)
- [Research Findings](../research.md)

---

## 9. Debugging Tips

### Backend Debugging

```bash
# Enable SQL logging
export LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_DATA_R2DBC=DEBUG

# Run with verbose output
mvn spring-boot:run -X

# Connect remote debugger on port 5005
mvn -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005"
```

### Frontend Debugging

```bash
# Enable network logging in browser console
localStorage.setItem('debug', '*'); 

# Use React DevTools browser extension

# Check API requests/responses in browser Network tab
```

---

## Questions?

Refer to the full spec documents or reach out to the feature team. Happy coding!
