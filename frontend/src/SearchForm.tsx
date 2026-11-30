import { useEffect, useState } from 'react'
import type { SearchCriteria } from './searchCriteria'

interface SearchFormProps {
  initialValues: SearchCriteria
  onSubmit: (criteria: SearchCriteria) => void
}

function SearchForm({ initialValues, onSubmit }: SearchFormProps) {
  const [values, setValues] = useState<SearchCriteria>(initialValues)

  useEffect(() => {
    setValues(initialValues)
  }, [
    initialValues.minPrice,
    initialValues.maxPrice,
    initialValues.minBedrooms,
    initialValues.city,
    initialValues.keyword,
    initialValues.targetBudget,
  ])

  function handleChange(field: keyof SearchCriteria) {
    return (event: React.ChangeEvent<HTMLInputElement>) => {
      setValues((previous) => ({ ...previous, [field]: event.target.value }))
    }
  }

  function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onSubmit(values)
  }

  return (
    <form className="search-form" onSubmit={handleSubmit}>
      <div className="search-form-fields">
        <label>
          Minimum price
          <input
            type="number"
            min="0"
            value={values.minPrice}
            onChange={handleChange('minPrice')}
          />
        </label>
        <label>
          Maximum price
          <input
            type="number"
            min="0"
            value={values.maxPrice}
            onChange={handleChange('maxPrice')}
          />
        </label>
        <label>
          Minimum bedrooms
          <input
            type="number"
            min="0"
            value={values.minBedrooms}
            onChange={handleChange('minBedrooms')}
          />
        </label>
        <label>
          City
          <input type="text" value={values.city} onChange={handleChange('city')} />
        </label>
        <label>
          Description keyword
          <input type="text" value={values.keyword} onChange={handleChange('keyword')} />
        </label>
      </div>

      <fieldset className="relevance-preferences">
        <legend>Relevance Preferences</legend>
        <label>
          Ideal Property Budget (Optional)
          <input
            type="number"
            min="0.01"
            step="0.01"
            value={values.targetBudget}
            onChange={handleChange('targetBudget')}
          />
        </label>
        <p className="relevance-preferences-hint">
          Optional — used to rank results by how closely they match your ideal budget. It never
          excludes a listing; leave it blank to see results in their normal order.
        </p>
      </fieldset>

      <button type="submit">Search</button>
    </form>
  )
}

export default SearchForm
