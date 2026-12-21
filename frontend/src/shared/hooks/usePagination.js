import { useCallback, useMemo, useState } from "react";

/**
 * Client-side pagination for lists the API returns in full.
 *
 *   const pg = usePagination(filteredRows);           // 10 per page
 *   rows = pg.pageItems
 *   <Pagination {...pg.paginationProps} />
 *
 * `resetKey` (optional) sends the user back to page 1 when filters/search change.
 */
export default function usePagination(items = [], initialPageSize = 10, resetKey = "") {
  const list = Array.isArray(items) ? items : [];
  const [pageSize, setPageSizeState] = useState(initialPageSize);
  // The page is remembered together with the filter key it was chosen under; when the
  // filter (or page size) changes the stored page no longer applies and we are on page 1.
  const key = `${resetKey}|${pageSize}`;
  const [pageState, setPageState] = useState({ page: 1, key });

  const total = list.length;
  const totalPages = Math.max(1, Math.ceil(total / pageSize));

  // Clamp too, so deleting the last row of the last page moves back a page.
  const page = Math.min(pageState.key === key ? pageState.page : 1, totalPages);

  const setPage = useCallback((p) => setPageState({ page: p, key }), [key]);
  const setPageSize = useCallback((n) => {
    setPageSizeState(n);
    setPageState({ page: 1, key: `${resetKey}|${n}` });
  }, [resetKey]);

  const pageItems = useMemo(
    () => list.slice((page - 1) * pageSize, page * pageSize),
    [list, page, pageSize]
  );

  return {
    pageItems,
    page,
    pageSize,
    total,
    totalPages,
    setPage,
    setPageSize,
    /** First row number on this page (for "#" columns) */
    offset: (page - 1) * pageSize,
    paginationProps: {
      page,
      pageSize,
      total,
      onPageChange: setPage,
      onPageSizeChange: setPageSize,
    },
  };
}
