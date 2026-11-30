export function toIataCode(rawValue: string): string {
  const upperCaseValue = rawValue.toUpperCase();
  let cleanCode = '';
  for (const character of upperCaseValue) {
    if (isIataCharacter(character)) {
      cleanCode += character;
    }
  }
  return cleanCode;
}

function isIataCharacter(character: string): boolean {
  const isLetter = character >= 'A' && character <= 'Z';
  const isDigit = character >= '0' && character <= '9';
  return isLetter || isDigit;
}
