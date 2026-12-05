import { ChevronLeft, ChevronRight, List } from "lucide-react";

/**
 * Navigation bar for detail pages:
 *   [<  Back to <parent>]                         [≡ Back to <List>] [<] 2 / 3 [>]
 * Pass `pager` from useSiblingNav() to enable the previous / next arrows.
 */
export default function DetailNav({ parentLabel, onParent, listLabel, onList, pager }) {
  const showPager = pager && pager.total > 1 && pager.index >= 0;
  const arrow = "h-9 w-9 flex items-center justify-center border border-gray-300 bg-white text-gray-700 hover:bg-gray-50 disabled:opacity-40 disabled:cursor-not-allowed";

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        {onParent && (
          <button onClick={onParent} className="flex items-center text-sm text-gray-500 hover:text-gray-700">
            <ChevronLeft size={16} className="mr-1" /> Back to {parentLabel}
          </button>
        )}
      </div>

      <div className="flex items-center gap-2">
        {onList && (
          <button
            onClick={onList}
            className="flex items-center gap-2 h-9 px-4 text-sm font-medium border border-gray-300 rounded-md bg-white text-gray-800 hover:bg-gray-50"
          >
            <List size={16} /> Back to {listLabel}
          </button>
        )}
        {showPager && (
          <div className="flex items-center gap-2">
            <button type="button" aria-label="Previous" className={`${arrow} rounded-md`} disabled={!pager.hasPrev} onClick={pager.onPrev}>
              <ChevronLeft size={16} />
            </button>
            <span className="text-sm text-gray-500 min-w-12 text-center">{pager.index + 1} / {pager.total}</span>
            <button type="button" aria-label="Next" className={`${arrow} rounded-md`} disabled={!pager.hasNext} onClick={pager.onNext}>
              <ChevronRight size={16} />
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
