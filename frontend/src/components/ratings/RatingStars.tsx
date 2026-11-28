import { Star } from 'lucide-react';

type Props = {
  score: number;
};

export function RatingStars({ score }: Props) {
  const value = Math.min(5, Math.max(0, score));

  return (
    <span
      role="img"
      aria-label={`${value.toFixed(1)} out of 5 stars`}
      className="relative inline-flex shrink-0 align-middle"
    >
      <span aria-hidden="true" className="flex gap-1 text-slate-600">
        {[1, 2, 3, 4, 5].map((star) => (
          <Star key={star} size={18} />
        ))}
      </span>

      <span
        aria-hidden="true"
        className="pointer-events-none absolute inset-y-0 left-0 overflow-hidden"
        style={{ width: `${(value / 5) * 100}%` }}
      >
        <span className="flex w-max gap-1 text-amber-400">
          {[1, 2, 3, 4, 5].map((star) => (
            <Star key={star} size={18} fill="currentColor" />
          ))}
        </span>
      </span>
    </span>
  );
}
