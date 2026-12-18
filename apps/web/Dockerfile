# syntax=docker/dockerfile:1
# Build context: the repository root (pnpm workspace + lockfile).
FROM node:25-alpine AS build
ENV ASTRO_TELEMETRY_DISABLED=1
RUN corepack enable
WORKDIR /repo
COPY package.json pnpm-workspace.yaml pnpm-lock.yaml ./
COPY apps/web/package.json ./apps/web/
RUN pnpm install --frozen-lockfile --filter @ataumutozsoy/web
COPY apps/web ./apps/web
RUN pnpm --dir apps/web build && pnpm --filter @ataumutozsoy/web deploy --prod --legacy /out

# Runtime stage: built server + production dependencies only, non-root.
FROM node:25-alpine
ENV NODE_ENV=production HOST=0.0.0.0 PORT=4321 ASTRO_TELEMETRY_DISABLED=1
WORKDIR /app
COPY --from=build /out/node_modules ./node_modules
COPY --from=build /repo/apps/web/dist ./dist
USER node
EXPOSE 4321
CMD ["node", "./dist/server/entry.mjs"]
