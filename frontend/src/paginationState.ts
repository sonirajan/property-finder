export interface PaginationState {
  page: number
  pageSize: number
}

export const defaultPagination: PaginationState = { page: 1, pageSize: 5 }

export function paginationStateFromParams(params: URLSearchParams): PaginationState {
  return {
    page: parsePositiveInt(params.get('page'), defaultPagination.page),
    pageSize: parsePositiveInt(params.get('pageSize'), defaultPagination.pageSize),
  }
}

// Mutates params in place, mirroring paramsFromSearchCriteria's style. Default values are
// omitted from the canonical URL; an explicitly different pageSize (e.g. from a shared URL)
// is preserved rather than silently discarded.
export function applyPaginationParams(params: URLSearchParams, pagination: PaginationState): void {
  if (pagination.page !== defaultPagination.page) {
    params.set('page', String(pagination.page))
  }
  if (pagination.pageSize !== defaultPagination.pageSize) {
    params.set('pageSize', String(pagination.pageSize))
  }
}

function parsePositiveInt(raw: string | null, fallback: number): number {
  if (raw === null) {
    return fallback
  }
  const parsed = Number(raw)
  return Number.isInteger(parsed) && parsed >= 1 ? parsed : fallback
}
