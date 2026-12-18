/**
 * Reads the API's health report on the server (never from the browser).
 * The report is reachable only on the stack's internal network (spec 0001, AC-11).
 */

/** How long the page waits for the API before answering 503 (spec 0001, Requirement 3). */
export const API_TIMEOUT_MS = 2000;

export const DEFAULT_HEALTH_URL = 'http://api:8081/actuator/health';

export type SiteStatus =
  | {
      kind: 'ok';
      apiVersion: string;
      database: 'up' | 'down';
      schemaVersion: string | null;
    }
  | { kind: 'unavailable' };

interface HealthComponent {
  status?: string;
  details?: Record<string, unknown>;
}

interface HealthReport {
  status?: string;
  components?: Record<string, HealthComponent | undefined>;
}

export interface StatusOptions {
  url?: string;
  timeoutMs?: number;
  fetchImpl?: typeof fetch;
}

function healthUrl(): string {
  return process.env['API_HEALTH_URL'] ?? DEFAULT_HEALTH_URL;
}

function asText(value: unknown): string | null {
  return typeof value === 'string' || typeof value === 'number' ? String(value) : null;
}

/** Maps the API's health report to what the page shows; any failure becomes "unavailable". */
export async function getSiteStatus(options: StatusOptions = {}): Promise<SiteStatus> {
  const { url = healthUrl(), timeoutMs = API_TIMEOUT_MS, fetchImpl = fetch } = options;
  try {
    const response = await fetchImpl(url, {
      signal: AbortSignal.timeout(timeoutMs),
      headers: { accept: 'application/json' },
    });
    // 503 is the API's own "database down" answer: it still carries a report.
    if (response.status !== 200 && response.status !== 503) {
      return { kind: 'unavailable' };
    }
    const report = (await response.json()) as HealthReport;
    const app = report.components?.['app'];
    const apiVersion = asText(app?.details?.['version']);
    if (apiVersion === null) {
      return { kind: 'unavailable' };
    }
    return {
      kind: 'ok',
      apiVersion,
      database: report.components?.['db']?.status === 'UP' ? 'up' : 'down',
      schemaVersion: asText(app?.details?.['schemaVersion']),
    };
  } catch {
    // Refused, reset, timed out or not JSON: the page never shows the cause (AC-3).
    return { kind: 'unavailable' };
  }
}
