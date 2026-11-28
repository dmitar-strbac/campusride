import { ChevronLeft, ChevronRight, MessageSquare } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/bookingsApi';
import { ratingsApi } from '../../api/ratingsApi';
import type { RatingPage } from '../../types/rating';
import { RatingStars } from './RatingStars';

type Props = {
  userId: number;
  token: string;
};

function formatDate(value: string) {
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(value));
}

export function ReceivedRatings({ userId, token }: Props) {
  const [page, setPage] = useState(0);
  const [attempt, setAttempt] = useState(0);
  const [data, setData] = useState<RatingPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();

    void ratingsApi
      .getReceived(userId, page, token, controller.signal)
      .then((result) => {
        if (controller.signal.aborted) return;
        setData(result);
        setError('');
      })
      .catch((requestError: unknown) => {
        if (controller.signal.aborted) return;
        setError(getApiErrorMessage(requestError, 'Reviews could not be loaded.'));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [userId, page, token, attempt]);

  function changePage(next: number) {
    setLoading(true);
    setError('');
    setPage(next);
  }

  function retry() {
    setLoading(true);
    setError('');
    setAttempt((current) => current + 1);
  }

  return (
    <section className="feature-card overflow-hidden" aria-labelledby="reviews-heading">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/10 p-6">
        <div>
          <h2 id="reviews-heading" className="text-xl font-bold text-white">
            Traveler reviews
          </h2>
          <p className="mt-2 text-sm text-slate-400">
            Feedback from people who shared a completed ride.
          </p>
        </div>

        {data && (
          <span className="rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs font-medium text-slate-300">
            {data.totalElements} {data.totalElements === 1 ? 'review' : 'reviews'}
          </span>
        )}
      </div>

      <div aria-busy={loading}>
        {loading ? (
          <p role="status" className="p-10 text-center text-sm text-slate-400">
            Loading reviews...
          </p>
        ) : error ? (
          <div className="space-y-4 p-6">
            <p role="alert" className="feature-error">
              {error}
            </p>
            <button type="button" onClick={retry} className="app-button-secondary">
              Try again
            </button>
          </div>
        ) : !data || data.totalElements === 0 ? (
          <div className="px-6 py-12 text-center">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-500/10 text-blue-300">
              <MessageSquare size={25} aria-hidden="true" />
            </div>
            <h3 className="mt-4 font-semibold text-white">No reviews yet</h3>
            <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-slate-400">
              Reviews will appear here after fellow travelers leave feedback.
            </p>
          </div>
        ) : data.content.length === 0 ? (
          <p className="p-8 text-sm text-slate-400">No reviews on this page.</p>
        ) : (
          <div className="divide-y divide-white/10">
            {data.content.map((rating) => (
              <article key={rating.id} className="p-6">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <Link
                      to={`/users/${rating.reviewerId}`}
                      className="font-semibold text-white transition hover:text-blue-300"
                    >
                      {rating.reviewerName}
                    </Link>
                    <p className="mt-1 text-xs text-slate-500">{formatDate(rating.createdAt)}</p>
                  </div>
                  <RatingStars score={rating.score} />
                </div>

                {rating.comment ? (
                  <p className="mt-4 whitespace-pre-wrap break-words text-sm leading-7 text-slate-300">
                    {rating.comment}
                  </p>
                ) : (
                  <p className="mt-4 text-sm text-slate-500">Left a rating without a comment.</p>
                )}
              </article>
            ))}
          </div>
        )}
      </div>

      {data && data.totalPages > 1 && (
        <nav
          aria-label="Review pages"
          className="flex items-center justify-between gap-3 border-t border-white/10 px-6 py-4"
        >
          <button
            type="button"
            disabled={loading || page === 0}
            onClick={() => changePage(page - 1)}
            className="app-button-secondary px-3"
            aria-label="Previous page of reviews"
          >
            <ChevronLeft size={18} aria-hidden="true" />
            <span className="hidden sm:inline">Previous</span>
          </button>

          <p className="text-sm text-slate-400">
            {page + 1} / {data.totalPages}
          </p>

          <button
            type="button"
            disabled={loading || page >= data.totalPages - 1}
            onClick={() => changePage(page + 1)}
            className="app-button-secondary px-3"
            aria-label="Next page of reviews"
          >
            <span className="hidden sm:inline">Next</span>
            <ChevronRight size={18} aria-hidden="true" />
          </button>
        </nav>
      )}
    </section>
  );
}
