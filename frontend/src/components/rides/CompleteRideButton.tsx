import { CheckCircle2, Flag } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { getApiErrorMessage } from '../../api/bookingsApi';
import { ridesApi } from '../../api/ridesApi';
import { useAuth } from '../../context/useAuth';
import { useNow } from '../../hooks/useNow';
import type { Ride } from '../../types/ride';

type Props = {
  ride: Ride;
  onCompleted: (ride: Ride) => void;
};

export function CompleteRideButton({ ride, onCompleted }: Props) {
  const { token, user } = useAuth();
  const now = useNow();
  const [open, setOpen] = useState(false);

  const canComplete =
    user?.id === ride.driverId &&
    ride.status === 'ACTIVE' &&
    new Date(ride.departureTime).getTime() <= now;

  if (!token || !canComplete) return null;

  return (
    <>
      <button type="button" onClick={() => setOpen(true)} className="app-button-primary">
        <Flag size={17} aria-hidden="true" />
        Complete ride
      </button>

      {open &&
        createPortal(
          <CompleteRideDialog
            ride={ride}
            token={token}
            onClose={() => setOpen(false)}
            onCompleted={onCompleted}
          />,
          document.body,
        )}
    </>
  );
}

function CompleteRideDialog({
  ride,
  token,
  onClose,
  onCompleted,
}: Props & {
  token: string;
  onClose: () => void;
}) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const cancelRef = useRef<HTMLButtonElement>(null);
  const active = useRef(true);
  const submitting = useRef(false);

  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    active.current = true;
    const dialog = dialogRef.current;

    dialog?.showModal();
    cancelRef.current?.focus();

    return () => {
      active.current = false;
      dialog?.close();
    };
  }, []);

  async function complete() {
    if (submitting.current) return;

    submitting.current = true;
    setSaving(true);
    setError('');

    try {
      const updated = await ridesApi.completeRide(ride.id, token);

      if (!active.current) return;

      onCompleted(updated);
      onClose();
    } catch (requestError: unknown) {
      if (active.current) {
        setError(getApiErrorMessage(requestError, 'The ride could not be completed.'));
      }
    } finally {
      submitting.current = false;
      if (active.current) setSaving(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={`complete-title-${ride.id}`}
      aria-describedby={`complete-description-${ride.id}`}
      onCancel={(event) => {
        event.preventDefault();
        if (!submitting.current) onClose();
      }}
      className="ride-dialog m-auto max-h-[90svh] w-[calc(100%-2rem)] max-w-md overflow-y-auto rounded-3xl border border-white/10 bg-[#0d1b2e] p-6 text-slate-200 shadow-2xl sm:p-8"
    >
      <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-500/10 text-blue-300">
        <CheckCircle2 size={28} aria-hidden="true" />
      </div>

      <h2 id={`complete-title-${ride.id}`} className="mt-5 text-2xl font-bold text-white">
        Arrived at your destination?
      </h2>

      <p id={`complete-description-${ride.id}`} className="mt-3 text-sm leading-7 text-slate-400">
        Mark your trip from {ride.origin} to {ride.destination} as completed. You and your accepted
        passengers will then be able to review each other.
      </p>

      <p className="mt-3 text-xs leading-5 text-slate-500">
        Only confirm once the journey has finished. This action cannot be undone.
      </p>

      {error && (
        <p role="alert" className="feature-error mt-5">
          {error}
        </p>
      )}

      <div className="mt-7 flex flex-col gap-3 sm:flex-row">
        <button
          ref={cancelRef}
          type="button"
          onClick={onClose}
          disabled={saving}
          className="app-button-secondary flex-1"
        >
          Not yet
        </button>

        <button
          type="button"
          onClick={() => void complete()}
          disabled={saving}
          className="app-button-primary flex-1"
        >
          {saving ? 'Completing...' : 'Complete ride'}
        </button>
      </div>
    </dialog>
  );
}
