# ONLYOFFICE React Frontend

This is the React frontend for the ONLYOFFICE Document Server Integration.

## Setup

1. Install dependencies:
```bash
npm install
```

2. Start development server:
```bash
npm run dev
```

The frontend will run on http://localhost:3000

## Build

To build for production:
```bash
npm run build
```

## Configuration

The API base URL can be configured via environment variable:
- Create a `.env` file
- Add: `VITE_API_URL=http://localhost:4000`

## Backend API

The frontend communicates with the Spring Boot backend API at `/api/*` endpoints.

