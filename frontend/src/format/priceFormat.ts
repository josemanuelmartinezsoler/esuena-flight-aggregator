const priceFormatterByCurrency = new Map<string, Intl.NumberFormat>();

export function formatPrice(amount: number, currencyCode: string): string {
  const formatter = priceFormatterFor(currencyCode);
  if (formatter === null) {
    return `${amount.toFixed(2)} ${currencyCode}`;
  }
  return formatter.format(amount);
}

function priceFormatterFor(currencyCode: string): Intl.NumberFormat | null {
  const cachedFormatter = priceFormatterByCurrency.get(currencyCode);
  if (cachedFormatter !== undefined) {
    return cachedFormatter;
  }
  try {
    const newFormatter = new Intl.NumberFormat('en-GB', {
      style: 'currency',
      currency: currencyCode,
      useGrouping: 'always',
    });
    priceFormatterByCurrency.set(currencyCode, newFormatter);
    return newFormatter;
  } catch {
    return null;
  }
}
