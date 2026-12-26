FROM node:24-alpine
WORKDIR /app
COPY package.json pnpm-lock.yaml ./
RUN npm install -g pnpm@11.25.0 && pnpm install --frozen-lockfile --prod
COPY server.mjs profile-sync.mjs patient-devices.mjs ai-usage.mjs delivery.mjs gmail.mjs mail-attachments.mjs mail-ledger.mjs cleanup.mjs public-pages.mjs ./
COPY private-ota.mjs call-devices.mjs call-profiles.mjs call-transcript.mjs calls.mjs call-store.mjs call-page.mjs call-push.mjs call-ice.mjs call-group.mjs ai-draft.mjs ./
COPY localization.mjs ./
COPY localization/ ./localization/
USER node
EXPOSE 8080
CMD ["node", "server.mjs"]
