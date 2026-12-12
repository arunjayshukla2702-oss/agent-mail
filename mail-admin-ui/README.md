# mail-admin-ui — CardOps operator UI

Angular 17 (standalone components + signals) + Tailwind CSS + Angular Material.
Built into the deployable JAR's `static/` folder by the backend's `with-ui` Maven profile.

## Develop

```bash
npm install
npm start          # ng serve on http://localhost:4200, proxies /api + /ws to :8080
```

Run the backend separately (`mvn -DskipUI spring-boot:run -Dspring-boot.run.profiles=dev`).

## Build (standalone)

```bash
npm run build      # → dist/mail-admin-ui/browser
```

## Build into the JAR

From the repo root:

```bash
mvn -Pwith-ui clean package
```

This runs `npm ci && npm run build` via the frontend-maven-plugin and copies
`dist/mail-admin-ui/browser/*` into `mail-platform/src/main/resources/static/`,
so `java -jar` serves the SPA at `/`.

## Structure (mirrors §18)

```
src/app/
├── core/
│   ├── api/        TicketApiService (REST)
│   ├── realtime/   RealtimeService (WebSocket → events)
│   └── models/     DTO interfaces
└── features/
    └── inbox/      one-screen inbox: list + thread + AI draft + action bar (§10.3)
```

The Phase-1 scaffold ships the inbox screen (simulate, ticket list, conversation
thread with the dashed AI-draft bubble, Approve/Escalate/Undo). The remaining
feature routes from §18 (approval, resolution, analytics, templates, policies,
incidents, training-data, settings) plug into the same `app.routes.ts`.
