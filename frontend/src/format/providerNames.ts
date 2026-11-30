export function displayProviderName(providerCode: string): string {
  if (providerCode === '') {
    return providerCode;
  }
  const lowerCaseName = providerCode.toLowerCase();
  return lowerCaseName.charAt(0).toUpperCase() + lowerCaseName.slice(1);
}
