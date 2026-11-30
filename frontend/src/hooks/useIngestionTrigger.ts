import { useState } from 'react';
import { ApiError } from '../api/httpClient';
import { triggerIngestion } from '../api/ingestionsApi';
import type { IngestionReport } from '../api/types';

export interface IngestionTrigger {
  isRunning: boolean;
  lastReport: IngestionReport | null;
  errorMessage: string | null;
  runIngestionNow: () => Promise<IngestionReport | null>;
}

export function useIngestionTrigger(): IngestionTrigger {
  const [isRunning, setIsRunning] = useState(false);
  const [lastReport, setLastReport] = useState<IngestionReport | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  async function runIngestionNow(): Promise<IngestionReport | null> {
    if (isRunning) {
      return null;
    }
    setIsRunning(true);
    setErrorMessage(null);
    try {
      const report = await triggerIngestion();
      setLastReport(report);
      return report;
    } catch (error) {
      setErrorMessage(describeIngestionError(error));
      return null;
    } finally {
      setIsRunning(false);
    }
  }

  return { isRunning, lastReport, errorMessage, runIngestionNow };
}

function describeIngestionError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.httpStatus === 409) {
      return 'An ingestion is already running. Wait for it to finish before launching another.';
    }
    if (error.httpStatus === 429) {
      return 'Too many ingestions in a row: wait a few seconds before launching another.';
    }
    if (error.httpStatus === 401 || error.httpStatus === 403) {
      return 'Access denied.';
    }
    if (error.httpStatus === 502 || error.httpStatus === 503 || error.httpStatus === 504) {
      return 'The ingestion service is not answering right now. Try again in a few seconds.';
    }
    return error.message;
  }
  if (error instanceof Error) {
    return error.message;
  }
  return 'Unknown error launching the ingestion';
}
