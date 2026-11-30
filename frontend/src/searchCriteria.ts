export interface SearchCriteria {
  minPrice: string
  maxPrice: string
  minBedrooms: string
  city: string
  keyword: string
  targetBudget: string
}

export const emptySearchCriteria: SearchCriteria = {
  minPrice: '',
  maxPrice: '',
  minBedrooms: '',
  city: '',
  keyword: '',
  targetBudget: '',
}

export function searchCriteriaFromParams(params: URLSearchParams): SearchCriteria {
  return {
    minPrice: params.get('minPrice') ?? '',
    maxPrice: params.get('maxPrice') ?? '',
    minBedrooms: params.get('minBedrooms') ?? '',
    city: params.get('city') ?? '',
    keyword: params.get('keyword') ?? '',
    targetBudget: params.get('targetBudget') ?? '',
  }
}

export function paramsFromSearchCriteria(criteria: SearchCriteria): URLSearchParams {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(criteria)) {
    const trimmed = value.trim()
    if (trimmed !== '') {
      params.set(key, trimmed)
    }
  }
  return params
}

export function canonicalSearchString(criteria: SearchCriteria): string {
  const params = paramsFromSearchCriteria(criteria)
  const query = params.toString()
  return query === '' ? '' : `?${query}`
}
