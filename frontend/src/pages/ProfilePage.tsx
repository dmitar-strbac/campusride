import { ArrowLeft, CarFront, Mail, RefreshCw, Star, Users } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getApiErrorMessage } from '../api/bookingsApi';
import { profilesApi } from '../api/profilesApi';
import { RatingStars } from '../components/ratings/RatingStars';
import { ReceivedRatings } from '../components/ratings/ReceivedRatings';
import { useAuth } from '../context/useAuth';
import type { UserProfile } from '../types/profile';

type ProfileData = {
  profile: UserProfile;
  email: string | null;
};

export function ProfilePage() {
  const { userId: routeUserId } = useParams();
  const { token, user } = useAuth();
  const [revision, setRevision] = useState(0);

  if (!token || !user) return null;

  const userId = routeUserId === undefined ? user.id : Number(routeUserId);

  if (!Number.isSafeInteger(userId) || userId < 1) {
    return (
      <main className="feature-page">
        <div className="feature-container">
          <p role="alert" className="feature-error">
            Invalid profile link.
          </p>
          <Link to="/rides" className="app-button-secondary">
            Browse rides
          </Link>
        </div>
      </main>
    );
  }

  return (
    <ProfileContent
      key={`${token}:${userId}:${revision}`}
      userId={userId}
      token={token}
      isOwn={userId === user.id}
      onRefresh={() => setRevision((current) => current + 1)}
    />
  );
}

function ProfileContent({
  userId,
  token,
  isOwn,
  onRefresh,
}: {
  userId: number;
  token: string;
  isOwn: boolean;
  onRefresh: () => void;
}) {
  const [data, setData] = useState<ProfileData | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const controller = new AbortController();

    async function load(): Promise<ProfileData> {
      if (isOwn) {
        const result = await profilesApi.getMine(token, controller.signal);
        return { profile: result.profile, email: result.email };
      }

      const profile = await profilesApi.getById(userId, token, controller.signal);

      return { profile, email: null };
    }

    void load()
      .then((result) => {
        if (!controller.signal.aborted) setData(result);
      })
      .catch((requestError: unknown) => {
        if (!controller.signal.aborted) {
          setError(getApiErrorMessage(requestError, 'This profile could not be loaded.'));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [userId, token, isOwn]);

  const profile = data?.profile;

  return (
    <main className="feature-page">
      <div className="feature-container">
        <header className="flex flex-wrap items-end justify-between gap-5">
          <div>
            <p className="feature-eyebrow">{isOwn ? 'My profile' : 'Community'}</p>
            <h1 className="feature-title">
              {isOwn ? 'Your traveler profile' : 'Traveler profile'}
            </h1>
            <p className="mt-3 max-w-xl text-slate-400">
              {isOwn
                ? 'Your journeys, your reputation, and the people you have traveled with.'
                : 'Get to know the person behind the journey.'}
            </p>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={loading}
            className="app-button-secondary"
          >
            <RefreshCw size={17} aria-hidden="true" />
            Refresh
          </button>
        </header>

        {loading ? (
          <div className="feature-card p-10">
            <p role="status" className="text-center text-sm text-slate-400">
              Loading profile...
            </p>
          </div>
        ) : error || !profile ? (
          <div className="feature-card space-y-5 p-6">
            <p role="alert" className="feature-error">
              {error || 'Profile not found.'}
            </p>
            <button type="button" onClick={onRefresh} className="app-button-secondary">
              Try again
            </button>
          </div>
        ) : (
          <>
            <section className="feature-card relative overflow-hidden p-6 sm:p-8">
              <div
                aria-hidden="true"
                className="pointer-events-none absolute -right-16 -top-24 h-64 w-64 rounded-full bg-blue-500/10 blur-3xl"
              />

              <div className="relative flex flex-col gap-6 sm:flex-row sm:items-center">
                <div
                  aria-hidden="true"
                  className="flex h-24 w-24 shrink-0 items-center justify-center rounded-3xl border border-blue-400/25 bg-gradient-to-br from-blue-500/25 to-blue-500/5 text-3xl font-bold text-blue-200"
                >
                  {profile.firstName.charAt(0).toUpperCase()}
                  {profile.lastName.charAt(0).toUpperCase()}
                </div>

                <div className="min-w-0 flex-1">
                  <p className="text-xs font-semibold uppercase tracking-[0.2em] text-blue-300">
                    CampusRide traveler
                  </p>
                  <h2 className="mt-2 break-words text-2xl font-bold text-white sm:text-3xl">
                    {profile.firstName} {profile.lastName}
                  </h2>

                  {data.email && (
                    <div className="mt-3">
                      <p className="flex items-center gap-2 text-sm text-slate-400">
                        <Mail size={16} className="shrink-0" aria-hidden="true" />
                        <span className="break-all">{data.email}</span>
                      </p>
                      <p className="mt-1 text-xs text-slate-500">
                        Your email is only visible to you.
                      </p>
                    </div>
                  )}
                </div>

                <div className="rounded-2xl border border-amber-400/15 bg-amber-400/5 p-5 sm:min-w-48">
                  <p className="text-xs font-medium uppercase tracking-wider text-amber-200/70">
                    Community rating
                  </p>

                  {profile.ratings.averageScore !== null ? (
                    <>
                      <p className="mt-2 text-3xl font-bold text-white">
                        {profile.ratings.averageScore.toFixed(1)}
                        <span className="ml-1 text-base font-normal text-slate-500">/ 5</span>
                      </p>
                      <div className="mt-2">
                        <RatingStars score={profile.ratings.averageScore} />
                      </div>
                      <p className="mt-2 text-xs text-slate-400">
                        Based on {profile.ratings.ratingCount}{' '}
                        {profile.ratings.ratingCount === 1 ? 'review' : 'reviews'}
                      </p>
                    </>
                  ) : (
                    <p className="mt-3 text-sm text-slate-300">No ratings yet</p>
                  )}
                </div>
              </div>
            </section>

            <section aria-label="Traveler statistics" className="grid gap-4 sm:grid-cols-3">
              <div className="feature-card p-6">
                <CarFront size={22} className="text-blue-300" aria-hidden="true" />
                <p className="mt-4 text-3xl font-bold text-white">
                  {profile.completedRidesAsDriver}
                </p>
                <p className="mt-1 text-sm text-slate-400">Trips as a driver</p>
              </div>

              <div className="feature-card p-6">
                <Users size={22} className="text-emerald-300" aria-hidden="true" />
                <p className="mt-4 text-3xl font-bold text-white">
                  {profile.completedRidesAsPassenger}
                </p>
                <p className="mt-1 text-sm text-slate-400">Trips as a passenger</p>
              </div>

              <div className="feature-card p-6">
                <Star size={22} className="text-amber-300" aria-hidden="true" />
                <p className="mt-4 text-3xl font-bold text-white">{profile.ratings.ratingCount}</p>
                <p className="mt-1 text-sm text-slate-400">Reviews received</p>
              </div>
            </section>

            <ReceivedRatings userId={userId} token={token} />

            {isOwn && (
              <div className="flex flex-wrap gap-3">
                <Link to="/rides/my" className="app-button-secondary">
                  My rides
                </Link>
                <Link to="/bookings/my" className="app-button-secondary">
                  My bookings
                </Link>
              </div>
            )}
          </>
        )}

        <Link
          to="/rides"
          className="inline-flex items-center gap-2 text-sm text-slate-400 transition hover:text-blue-300"
        >
          <ArrowLeft size={16} aria-hidden="true" />
          Browse rides
        </Link>
      </div>
    </main>
  );
}
