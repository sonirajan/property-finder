export interface Listing {
  id: string
  source: string
  address: string
  city: string
  state: string
  zip: string
  price: number
  bedrooms: number
  bathrooms: number
  sqft: number
  latitude: number
  longitude: number
  listedDate: string
  status: string
  description: string
  relevanceScore?: number
}

export interface PagedListingResponse {
  items: Listing[]
  page: number
  pageSize: number
  totalItems: number
  totalPages: number
}
