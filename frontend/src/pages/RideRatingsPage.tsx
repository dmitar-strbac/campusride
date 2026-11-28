import { ArrowLeft, CheckCircle2, Star, Users } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getApiErrorMessage } from '../api/bookingsApi';
import { ratingsApi } from '../api/ratingsApi';
import { ridesApi } from '../api/ridesApi';
import { RatingForm } from '../components/ratings/RatingForm';
import { useAuth } from '../context/useAuth';
import type { Rating, RatingOptions } from '../types/rating';
import type { Ride } from '../types/ride';

type RatingData = {
  ride: Ride;
  options: RatingOptions;
};

export function RideRatingsPage() {
  const { rideId: rawRideId } = useParams();
  const { token, user } = useAuth();
  const [revision, setRevision] = useState(0);

  const rideId = Number(rawRideId);

  if (!token || !user) return null;

  if (!Number.isSafeInteger(rideId) || rideId < 1) {
    return (
      <main className="feature-page">
        <div className="feature-container">
          <p role="alert" className="feature-error">
            Invalid ride link.
          </p>
          <Link to="/bookings/my" className="app-button-secondary">
            My bookings
          </Link>
        </div>
      </main>
    );
  }

  return (
    <RideRatingsContent
      key={`${token}:${rideId}:${revision}`}
      rideId={rideId}
      token={token}
      currentUserId={user.id}
      onRefresh={() => setRevision((current) => current + 1)}
    />
  );
}

function RideRatingsContent({
  rideId,
  token,
  currentUserId,
  onRefresh,
}: {
  rideId: number;
  token: string;
  currentUserId: number;
  onRefresh: () => void;
}) {
  const [data, setData] = useState<RatingData | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();

    void Promise.all([
      ridesApi.getRide(rideId, token),
      ratingsApi.getOptions(rideId, token, controller.signal),
    ])
      .then(([ride, options]) => {
        if (active) setData({ ride, options });
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(getApiErrorMessage(requestError, 'Rating options could not be loaded.'));
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [rideId, token]);

  function handleRated(rating: Rating) {
    setData((current) => {
      if (!current) return current;

      return {
        ...current,
        options: {
          ...current.options,
          options: current.options.options.map((option) =>
            option.userId === rating.revieweeId
              ? {
                  ...option,
                  canRate: false,
                  existingRatingId: rating.id,
                  existingScore: rating.score,
                }
              : option,
          ),
        },
      };
    });
  }

  const isDriver = data?.ride.driverId === currentUserId;
  const completed = data?.options.rideStatus === 'COMPLETED';
  const options = data?.options.options ?? [];
  const submitted = options.filter((option) => option.existingRatingId !== null).length;
  const allSubmitted = options.length > 0 && submitted === options.length;

  return (
    <main className="feature-page">
      <div className="feature-container">
        <header>
          <p className="feature-eyebrow">Ride reviews</p>
          <h1 className="feature-title">How was the journey?</h1>
          <p className="mt-3 max-w-xl text-slate-400">
            A little feedback helps fellow students find good company for their next trip.
          </p>
        </header>

        {loading ? (
          <div className="feature-card p-10">
            <p role="status" className="text-center text-sm text-slate-400">
              Loading your ride...
            </p>
          </div>
        ) : error || !data ? (
          <div className="feature-card space-y-4 p-6">
            <p role="alert" className="feature-error">
              {error || 'Ride not found.'}
            </p>
            <button type="button" onClick={onRefresh} className="app-button-secondary">
              Try again
            </button>
          </div>
        ) : (
          <>
            <section className="feature-card flex flex-col justify-between gap-5 p-6 sm:flex-row sm:items-center">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-blue-300">
                  {isDriver ? 'You were the driver' : 'You were a passenger'}
                </p>
                <h2 className="mt-2 break-words text-xl font-bold text-white">
                  {data.ride.origin}
                  <span className="mx-2 text-slate-500">→</span>
                  {data.ride.destination}
                </h2>
                <p className="mt-2 text-sm text-slate-400">
                  {new Intl.DateTimeFormat('en-GB', {
                    dateStyle: 'medium',
                    timeStyle: 'short',
                  }).format(new Date(data.ride.departureTime))}
                </p>
              </div>

              <span className="inline-flex w-fit items-center gap-2 rounded-full border border-white/10 bg-white/5 px-4 py-2 text-sm text-slate-300">
                <Star size={16} className="text-amber-300" aria-hidden="true" />
                {submitted} / {options.length} reviewed
              </span>
            </section>

            {allSubmitted && (
              <div
                role="status"
                className="flex items-start gap-3 rounded-2xl border border-emerald-400/20 bg-emerald-400/5 p-5"
              >
                <CheckCircle2
                  size={21}
                  className="mt-0.5 shrink-0 text-emerald-300"
                  aria-hidden="true"
                />
                <div>
                  <p className="font-semibold text-emerald-200">You’re all done</p>
                  <p className="mt-1 text-sm leading-6 text-slate-400">
                    Thanks for helping the CampusRide community travel with confidence.
                  </p>
                </div>
              </div>
            )}

            {!completed && (
              <p className="rounded-2xl border border-blue-400/20 bg-blue-400/5 p-5 text-sm leading-6 text-slate-300">
                {data.options.rideStatus === 'CANCELLED'
                  ? 'This ride was cancelled. Reviews are not available.'
                  : 'Reviews become available when the driver marks the ride as completed.'}
              </p>
            )}

            {options.length === 0 ? (
              <div className="feature-card px-6 py-12 text-center">
                <Users size={30} className="mx-auto text-blue-300" aria-hidden="true" />
                <h2 className="mt-4 text-xl font-bold text-white">No travelers to review</h2>
                <p className="mt-2 text-sm text-slate-400">
                  Only passengers with accepted bookings can exchange reviews with the driver.
                </p>
              </div>
            ) : (
              <div className="grid items-start gap-5 lg:grid-cols-2">
                {options.map((option) => (
                  <RatingForm
                    key={option.userId}
                    rideId={rideId}
                    token={token}
                    option={option}
                    completed={completed}
                    onRated={handleRated}
                    onRefresh={onRefresh}
                  />
                ))}
              </div>
            )}
          </>
        )}

        <Link
          to={`/rides/${rideId}`}
          className="inline-flex items-center gap-2 text-sm text-slate-400 transition hover:text-blue-300"
        >
          <ArrowLeft size={16} aria-hidden="true" />
          Back to ride
        </Link>
      </div>
    </main>
  );
}
