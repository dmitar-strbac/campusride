import axios from 'axios';
import { CheckCircle2, Star } from 'lucide-react';
import { useEffect, useId, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/bookingsApi';
import { ratingsApi } from '../../api/ratingsApi';
import type { Rating, RatingOption } from '../../types/rating';
import { RatingStars } from './RatingStars';

type Props = {
  rideId: number;
  token: string;
  option: RatingOption;
  completed: boolean;
  onRated: (rating: Rating) => void;
  onRefresh: () => void;
};

const LABELS = ['Poor', 'Fair', 'Good', 'Very good', 'Excellent'];

export function RatingForm({ rideId, token, option, completed, onRated, onRefresh }: Props) {
  const formId = useId();
  const [score, setScore] = useState(0);
  const [comment, setComment] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [conflict, setConflict] = useState(false);

  const submitting = useRef(false);
  const active = useRef(true);

  useEffect(() => {
    active.current = true;
    return () => {
      active.current = false;
    };
  }, []);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    if (submitting.current || !option.canRate || score < 1 || score > 5) {
      return;
    }

    submitting.current = true;
    setSaving(true);
    setError('');

    try {
      const rating = await ratingsApi.create(
        rideId,
        {
          revieweeId: option.userId,
          score,
          comment: comment.trim() || null,
        },
        token,
      );

      if (active.current) onRated(rating);
    } catch (requestError: unknown) {
      if (!active.current) return;

      setError(
        getApiErrorMessage(
          requestError,
          'Your rating could not be confirmed. Refresh before retrying if the connection was interrupted.',
        ),
      );

      if (axios.isAxiosError(requestError) && requestError.response?.status === 409) {
        setConflict(true);
      }
    } finally {
      submitting.current = false;
      if (active.current) setSaving(false);
    }
  }

  return (
    <article className="feature-card overflow-hidden">
      <div className="flex items-center gap-4 border-b border-white/10 p-6">
        <div
          aria-hidden="true"
          className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-blue-500/15 font-bold text-blue-200"
        >
          {option.firstName.charAt(0).toUpperCase()}
          {option.lastName.charAt(0).toUpperCase()}
        </div>

        <div className="min-w-0">
          <Link
            to={`/users/${option.userId}`}
            className="break-words text-lg font-semibold text-white transition hover:text-blue-300"
          >
            {option.firstName} {option.lastName}
          </Link>
          <p className="mt-1 text-xs text-slate-500">View traveler profile</p>
        </div>
      </div>

      {option.existingRatingId !== null ? (
        <div className="p-6" role="status">
          <div className="flex items-center gap-2 text-sm font-semibold text-emerald-300">
            <CheckCircle2 size={18} aria-hidden="true" />
            Review submitted
          </div>

          {option.existingScore !== null && (
            <div className="mt-4">
              <RatingStars score={option.existingScore} />
            </div>
          )}

          <p className="mt-3 text-sm leading-6 text-slate-400">
            Thanks for sharing your experience with the community.
          </p>
        </div>
      ) : !option.canRate ? (
        <p className="p-6 text-sm leading-6 text-slate-400">
          {completed
            ? 'Rating is not available for this participant.'
            : 'You can leave a review once the driver marks this ride as completed.'}
        </p>
      ) : (
        <form onSubmit={(event) => void handleSubmit(event)} className="space-y-5 p-6">
          <fieldset disabled={saving || conflict}>
            <legend className="text-sm font-semibold text-slate-200">
              How was your experience?
            </legend>

            <div className="mt-3 flex flex-wrap gap-2">
              {[1, 2, 3, 4, 5].map((value) => (
                <label key={value} className="cursor-pointer">
                  <input
                    type="radio"
                    name={`${formId}-score`}
                    value={value}
                    checked={score === value}
                    onChange={() => setScore(value)}
                    className="peer sr-only"
                    required
                    aria-label={`${value} ${value === 1 ? 'star' : 'stars'} — ${LABELS[value - 1]}`}
                  />
                  <span
                    className={`flex h-11 w-11 items-center justify-center rounded-xl border transition peer-focus-visible:outline peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-blue-400 peer-disabled:cursor-not-allowed ${
                      value <= score
                        ? 'border-amber-400/40 bg-amber-400/10 text-amber-300'
                        : 'border-white/10 bg-white/5 text-slate-500 hover:border-amber-400/30 hover:text-amber-300'
                    }`}
                  >
                    <Star
                      size={22}
                      fill={value <= score ? 'currentColor' : 'none'}
                      aria-hidden="true"
                    />
                  </span>
                </label>
              ))}
            </div>

            <p className="mt-2 text-xs text-slate-400" aria-live="polite">
              {score ? LABELS[score - 1] : 'Choose a rating from 1 to 5.'}
            </p>

            <label
              htmlFor={`${formId}-comment`}
              className="mt-5 block text-sm font-semibold text-slate-200"
            >
              Your review <span className="font-normal text-slate-500">(optional)</span>
            </label>

            <textarea
              id={`${formId}-comment`}
              value={comment}
              onChange={(event) => setComment(event.target.value)}
              maxLength={500}
              rows={4}
              placeholder="Was your fellow traveler punctual, friendly, and easy to coordinate with?"
              className="mt-2 w-full resize-y rounded-xl border border-white/10 bg-[#091525] px-4 py-3 text-sm leading-6 text-white placeholder:text-slate-500 disabled:opacity-60"
            />

            <p className="mt-1 text-right text-xs text-slate-500">{comment.length}/500</p>
          </fieldset>

          {error && (
            <div className="space-y-3">
              <p role="alert" className="feature-error">
                {error}
              </p>
              <button
                type="button"
                onClick={onRefresh}
                className="text-sm font-semibold text-blue-300 hover:text-blue-200"
              >
                Refresh rating status
              </button>
            </div>
          )}

          <p className="text-xs leading-5 text-slate-500">
            Reviews appear on the traveler’s profile and cannot be edited after submission.
          </p>

          <button
            type="submit"
            disabled={saving || conflict || score === 0}
            className="app-button-primary w-full"
          >
            {saving ? 'Submitting...' : 'Submit review'}
          </button>
        </form>
      )}
    </article>
  );
}
