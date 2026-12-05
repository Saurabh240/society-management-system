import { useEffect, useState, useCallback } from "react";
import { useNavigate } from "react-router-dom";

const toList = (res) => {
  const d = res?.data;
  const list = d?.data?.content ?? d?.data ?? d?.content ?? d;
  return Array.isArray(list) ? list : [];
};

/**
 * Previous / next navigation between records of a list, for detail pages.
 *   fetchList  - () => Promise  (the same API call the list page uses)
 *   currentId  - id of the record being viewed
 *   pathFor    - (id, row) => route of the detail page for that id
 *   stateFor   - optional, (id, row) => router state to pass along when navigating
 *   getId      - optional, (row) => id (default row.id)
 */
export default function useSiblingNav({ fetchList, currentId, pathFor, stateFor, getId = (r) => r.id, filter }) {
  const navigate = useNavigate();
  const [rows, setRows] = useState([]);
  const ids = rows.map(getId);

  useEffect(() => {
    let alive = true;
    Promise.resolve()
      .then(fetchList)
      .then((res) => { if (alive) setRows(toList(res).filter((r) => getId(r) != null && (!filter || filter(r)))); })
      .catch(() => { if (alive) setRows([]); });
    return () => { alive = false; };
    // the list is only reloaded when the detail page itself is (re)opened
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const index = ids.findIndex((x) => String(x) === String(currentId));
  const go = useCallback((i) => {
    const row = rows[i];
    if (row == null) return;
    const id = getId(row);
    navigate(pathFor(id, row), stateFor ? { state: stateFor(id, row) } : undefined);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [rows, navigate, pathFor, stateFor]);

  return {
    index,
    total: ids.length,
    hasPrev: index > 0,
    hasNext: index >= 0 && index < ids.length - 1,
    onPrev: () => go(index - 1),
    onNext: () => go(index + 1),
  };
}
