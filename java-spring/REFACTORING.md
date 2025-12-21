# Refactoring Summary: React Frontend + REST API Backend

This document describes the refactoring from a server-side rendered (Thymeleaf) application to a separated React frontend and REST API backend.

## Changes Made

### Frontend (React)

**Location:** `/frontend/`

- **Technology Stack:**
  - React 18.2.0
  - React Router DOM 6.20.0
  - Axios for API calls
  - Vite as build tool

- **Structure:**
  ```
  frontend/
  ├── src/
  │   ├── pages/
  │   │   ├── IndexPage.jsx      # File list and management
  │   │   ├── EditorPage.jsx     # OnlyOffice editor integration
  │   │   └── ErrorPage.jsx      # Error handling
  │   ├── services/
  │   │   └── api.js             # API service layer
  │   ├── App.jsx                 # Main app component
  │   └── main.jsx               # Entry point
  ├── package.json
  └── vite.config.js
  ```

- **Key Features:**
  - All API calls go through `/api/*` endpoints
  - Proper error handling
  - OnlyOffice DocumentServer integration
  - File upload, download, create, delete functionality

### Backend (Spring Boot REST API)

**Changes to Controllers:**

1. **IndexController**
   - Changed from `@Controller` to `@RestController`
   - Added `@RequestMapping("/api")`
   - `index()` now returns `ResponseEntity<Map<String, Object>>` instead of view name
   - Removed Thymeleaf model attributes

2. **EditorController**
   - Changed from `@Controller` to `@RestController`
   - Added `@RequestMapping("/api")`
   - `index()` now returns `ResponseEntity<Map<String, Object>>` with all editor config data
   - Made cookies optional with defaults

3. **FileController**
   - Changed from `@Controller` to `@RestController`
   - Added `@RequestMapping("/api")`
   - Removed `@ResponseBody` annotations (not needed with `@RestController`)
   - Updated `create()` to return JSON instead of redirect
   - Made cookies optional with defaults

4. **IntegrationConfiguration**
   - Added CORS configuration via `WebMvcConfigurer`
   - Allows all origins for `/api/**` endpoints
   - Supports all HTTP methods and headers

### Dependencies

**Removed:**
- `spring-boot-starter-thymeleaf` (no longer needed)

**Kept:**
- All other dependencies remain the same
- Spring Boot Web for REST API

## API Endpoints

All endpoints are now under `/api/` prefix:

- `GET /api/` - Get index data (files, users, languages)
- `GET /api/editor` - Get editor configuration
- `GET /api/files` - Get files list
- `POST /api/upload` - Upload file
- `POST /api/converter` - Convert file
- `POST /api/delete` - Delete file
- `GET /api/download` - Download file
- `POST /api/track` - Track callback (DocumentServer)
- `POST /api/saveas` - Save as
- `POST /api/rename` - Rename file
- `POST /api/reference` - Reference data
- `GET /api/history` - Get history
- `GET /api/historydata` - Get history data
- `PUT /api/restore` - Restore version
- `GET /api/config` - Refresh config
- `GET /api/create` - Create file
- `GET /api/formats` - Get formats

## Running the Application

### Backend

```bash
# From project root
mvn spring-boot:run
```

Backend runs on: `http://localhost:4000`

### Frontend

```bash
# From frontend directory
cd frontend
npm install
npm run dev
```

Frontend runs on: `http://localhost:3000`

The Vite dev server is configured to proxy `/api` requests to `http://localhost:4000`.

## Configuration

### Backend

No changes needed to `application.properties`. All existing configuration remains valid.

### Frontend

Create `.env` file in `frontend/` directory:
```
VITE_API_URL=http://localhost:4000
```

## Migration Notes

1. **Static Assets:** CSS and images are still served from the backend at `/css/` and `/css/img/`. The frontend references these via absolute URLs.

2. **Cookies:** Cookie-based authentication is still supported. The frontend sends cookies with requests via `withCredentials: true` in axios config.

3. **OnlyOffice Integration:** The DocumentServer still calls the backend directly at `/track` endpoint (not through `/api/track`). This is intentional as DocumentServer needs direct access.

## Next Steps

1. Consider moving static assets to a CDN or the frontend build
2. Implement proper authentication (JWT tokens, etc.)
3. Add environment-specific configurations
4. Set up production build and deployment

