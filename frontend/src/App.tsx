import { useEffect, useState } from 'react'
import type { Listing } from './types'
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

function App() {
  const [state, setState] = useState<RequestState>({ status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setState({ status: 'loading' })

    fetch('/api/listings', { signal: controller.signal })
      .then((response) => {
        if (!response.ok) {
          throw new Error(`Request failed with status ${response.status}`)
        }
        return response.json() as Promise<Listing[]>
      })
      .then((listings) => {
        setState({ status: 'success', listings })
      })
      .catch((error: unknown) => {
        if (error instanceof DOMException && error.name === 'AbortError') {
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
  }, [])

  if (state.status === 'loading') {
    return (
      <main>
        <p role="status">Loading listings…</p>
      </main>
    )
  }

  if (state.status === 'error') {
    return (
      <main>
        <p role="alert">Couldn't load listings: {state.message}</p>
      </main>
    )
  }

  if (state.listings.length === 0) {
    return (
      <main>
        <h1>Property Listings</h1>
        <p>No listings are available right now.</p>
      </main>
    )
  }

  return (
    <main>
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
          </li>
        ))}
      </ul>
    </main>
  )
}

export default App
