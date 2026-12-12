export function formatRuntime(value: number | undefined): string {
  if (!Number.isFinite(value)) return "-- ms";
  return `${Math.round(value as number)} ms`;
}

export function formatMemory(value: number | undefined): string {
  if (!Number.isFinite(value)) return "-- MB";
  const memoryMb = value as number;
  return `${memoryMb >= 100 ? Math.round(memoryMb) : memoryMb.toFixed(1)} MB`;
}
