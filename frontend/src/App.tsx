import { useEffect, useState } from 'react'
import type { Listing } from './types'
import type { SearchCriteria } from './searchCriteria'
import { canonicalSearchString, searchCriteriaFromParams } from './searchCriteria'
import SearchForm from './SearchForm'
import './App.css'

type RequestState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; listings: Listing[] }

const currencyFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  maximumFractionDigits: 0,
})

function readAppliedCriteria(): SearchCriteria {
  return searchCriteriaFromParams(new URLSearchParams(window.location.search))
}

function App() {
  const [state, setState] = useState<RequestState>({ status: 'loading' })
  const [locationSearch, setLocationSearch] = useState(() => canonicalSearchString(readAppliedCriteria()))
  const [formInitialValues, setFormInitialValues] = useState<SearchCriteria>(readAppliedCriteria)

  useEffect(() => {
    const onPopState = () => {
      const criteria = readAppliedCriteria()
      setLocationSearch(canonicalSearchString(criteria))
      setFormInitialValues(criteria)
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
          throw new Error(`Request failed with status ${response.status}`)
        }
        return response.json() as Promise<Listing[]>
      })
      .then((listings) => {
        if (controller.signal.aborted) {
          return
        }
        setState({ status: 'success', listings })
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

  function handleSearchSubmit(criteria: SearchCriteria) {
    const newCanonical = canonicalSearchString(criteria)
    if (newCanonical !== locationSearch) {
      window.history.pushState(null, '', `${window.location.pathname}${newCanonical}${window.location.hash}`)
    }
    setFormInitialValues(criteria)
    setLocationSearch(newCanonical)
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

  if (state.listings.length === 0) {
    return (
      <main>
        {searchForm}
        <h1>Property Listings</h1>
        <p>No listings are available right now.</p>
      </main>
    )
  }

  return (
    <main>
      {searchForm}
      <h1>Property Listings</h1>
      <ul className="listing-list">
        {state.listings.map((listing) => (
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
    </main>
  )
}

export default App
