# Frontend Build Instructions

## Prerequisites
- Node.js (v16 or higher)
- npm

## Installation

If you encounter npm cache permission issues, use a local cache:

```bash
npm install --legacy-peer-deps --cache ./.npm-cache
```

Or fix npm cache permissions (if you have sudo access):
```bash
sudo chown -R $(whoami) ~/.npm
```

Then install normally:
```bash
npm install --legacy-peer-deps
```

## Development

Start the development server:
```bash
npm run dev
```

The frontend will run on `http://localhost:3000` with hot reload.

## Production Build

Build for production:
```bash
npm run build
```

The build output will be in the `dist/` directory.

## Preview Production Build

Preview the production build:
```bash
npm run preview
```

## Configuration

Create a `.env` file in the frontend directory:
```
VITE_API_URL=http://localhost:4000
```

## Notes

- The `--legacy-peer-deps` flag is used to handle React version compatibility
- The build uses Vite for fast builds and optimized output
- All API calls go through `/api/*` endpoints to the Spring Boot backend

