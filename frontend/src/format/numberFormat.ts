const COUNT_FORMATTER = new Intl.NumberFormat('en-GB', { useGrouping: 'always' });

export function formatCount(value: number): string {
  return COUNT_FORMATTER.format(value);
}
