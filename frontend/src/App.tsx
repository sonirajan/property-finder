import { useEffect, useState } from 'react'
import type { Listing, PagedListingResponse } from './types'
import type { SearchCriteria } from './searchCriteria'
import { paramsFromSearchCriteria, searchCriteriaFromParams } from './searchCriteria'
import type { PaginationState } from './paginationState'
import { applyPaginationParams, defaultPagination, paginationStateFromParams } from './paginationState'
import SearchForm from './SearchForm'
import PaginationControls from './PaginationControls'
import './App.css'

type RequestState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; result: PagedListingResponse }

const currencyFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  maximumFractionDigits: 0,
})

function readAppliedCriteria(): SearchCriteria {
  return searchCriteriaFromParams(new URLSearchParams(window.location.search))
}

function readAppliedPagination(): PaginationState {
  return paginationStateFromParams(new URLSearchParams(window.location.search))
}

// Reads the backend's {status, error, message} body for a failed request and returns its
// message, falling back to a generic one if the body is missing, isn't JSON, or has no
// usable message field (e.g. a network failure that never reached the backend at all).
async function readErrorMessage(response: Response): Promise<string> {
  try {
    const body: unknown = await response.json()
    if (body && typeof body === 'object' && typeof (body as { message?: unknown }).message === 'string') {
      return (body as { message: string }).message
    }
  } catch {
    // Response body wasn't valid JSON — fall through to the generic message below.
  }
  return `Request failed with status ${response.status}`
}

function buildLocationSearch(criteria: SearchCriteria, pagination: PaginationState): string {
  const params = paramsFromSearchCriteria(criteria)
  applyPaginationParams(params, pagination)
  const query = params.toString()
  return query === '' ? '' : `?${query}`
}

function App() {
  const [state, setState] = useState<RequestState>({ status: 'loading' })
  const [pagination, setPagination] = useState<PaginationState>(readAppliedPagination)
  const [locationSearch, setLocationSearch] = useState(() =>
    buildLocationSearch(readAppliedCriteria(), readAppliedPagination()),
  )
  const [formInitialValues, setFormInitialValues] = useState<SearchCriteria>(readAppliedCriteria)

  useEffect(() => {
    const onPopState = () => {
      const criteria = readAppliedCriteria()
      const nextPagination = readAppliedPagination()
      setLocationSearch(buildLocationSearch(criteria, nextPagination))
      setFormInitialValues(criteria)
      setPagination(nextPagination)
    }

    window.addEventListener('popstate', onPopState)
    return () => window.removeEventListener('popstate', onPopState)
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    setState({ status: 'loading' })

    fetch(`/api/listings/search${locationSearch}`, { signal: controller.signal })
      .then((response) => {
        if (!response.ok) {
          return readErrorMessage(response).then((message) => {
            throw new Error(message)
          })
        }
        return response.json() as Promise<PagedListingResponse>
      })
      .then((result) => {
        if (controller.signal.aborted) {
          return
        }
        setState({ status: 'success', result })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) {
          return
        }
        setState({
          status: 'error',
          message: error instanceof Error ? error.message : 'Unable to load listings.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [locationSearch])

  function navigateTo(newLocationSearch: string, nextPagination: PaginationState) {
    if (newLocationSearch !== locationSearch) {
      window.history.pushState(null, '', `${window.location.pathname}${newLocationSearch}${window.location.hash}`)
    }
    setPagination(nextPagination)
    setLocationSearch(newLocationSearch)
  }

  function handleSearchSubmit(criteria: SearchCriteria) {
    // A new search always resets to page 1, but preserves whatever pageSize is currently applied
    // (e.g. one restored from a shared URL) rather than resetting it to the default.
    const nextPagination: PaginationState = { page: defaultPagination.page, pageSize: pagination.pageSize }
    setFormInitialValues(criteria)
    navigateTo(buildLocationSearch(criteria, nextPagination), nextPagination)
  }

  function handlePageChange(newPage: number) {
    const nextPagination: PaginationState = { page: newPage, pageSize: pagination.pageSize }
    navigateTo(buildLocationSearch(formInitialValues, nextPagination), nextPagination)
  }

  const searchForm = <SearchForm initialValues={formInitialValues} onSubmit={handleSearchSubmit} />

  if (state.status === 'loading') {
    return (
      <main>
        {searchForm}
        <p role="status">Loading listings…</p>
      </main>
    )
  }

  if (state.status === 'error') {
    return (
      <main>
        {searchForm}
        <p role="alert">Couldn't load listings: {state.message}</p>
      </main>
    )
  }

  const { result } = state

  return (
    <main>
      {searchForm}
      <h1>Property Listings</h1>
      {result.totalItems === 0 ? (
        <p>No listings are available right now.</p>
      ) : (
        <>
          {result.totalPages > 0 && (
            <PaginationControls
              page={result.page}
              totalPages={result.totalPages}
              onPageChange={handlePageChange}
            />
          )}
          {result.items.length === 0 ? (
            <p>No listings on this page. Use Previous to go back to a page with results.</p>
          ) : (
            <ul className="listing-list">
              {result.items.map((listing: Listing) => (
                <li key={`${listing.source}-${listing.id}`} className="listing-card">
                  <h2>{listing.address}</h2>
                  <p className="listing-location">
                    {listing.city}, {listing.state} {listing.zip}
                  </p>
                  <p className="listing-stats">
                    {currencyFormatter.format(listing.price)} · {listing.bedrooms} bd ·{' '}
                    {listing.bathrooms} ba · {listing.sqft} sqft
                  </p>
                  {typeof listing.relevanceScore === 'number' && (
                    <p className="listing-relevance">Relevance: {listing.relevanceScore.toFixed(2)} / 100</p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </main>
  )
}

export default App
