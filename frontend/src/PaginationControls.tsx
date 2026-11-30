interface PaginationControlsProps {
  page: number
  totalPages: number
  onPageChange: (page: number) => void
}

function PaginationControls({ page, totalPages, onPageChange }: PaginationControlsProps) {
  function handlePrevious() {
    // If the current page is already beyond totalPages (e.g. an out-of-range shared URL),
    // a plain decrement would still overshoot. Jump straight to the last valid page instead.
    onPageChange(Math.min(page - 1, totalPages))
  }

  function handleNext() {
    onPageChange(page + 1)
  }

  return (
    <nav className="pagination" aria-label="Search results pages">
      <button type="button" disabled={page <= 1} onClick={handlePrevious}>
        Previous
      </button>
      <span aria-live="polite">
        Page {page} of {totalPages}
      </span>
      <button type="button" disabled={page >= totalPages} onClick={handleNext}>
        Next
      </button>
    </nav>
  )
}

export default PaginationControls
