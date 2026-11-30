export interface Airport {
  code: string;
  city: string;
  name: string;
  country: string;
}

// The same 40 airports the mock providers fly between (EuropeanTravelReferenceData.java).
export const AIRPORTS: Airport[] = [
  { code: 'MAD', city: 'Madrid', name: 'Barajas', country: 'Spain' },
  { code: 'BCN', city: 'Barcelona', name: 'El Prat', country: 'Spain' },
  { code: 'VLC', city: 'Valencia', name: 'Manises', country: 'Spain' },
  { code: 'SVQ', city: 'Seville', name: 'San Pablo', country: 'Spain' },
  { code: 'BIO', city: 'Bilbao', name: 'Loiu', country: 'Spain' },
  { code: 'AGP', city: 'Malaga', name: 'Costa del Sol', country: 'Spain' },
  { code: 'PMI', city: 'Palma de Mallorca', name: 'Son Sant Joan', country: 'Spain' },
  { code: 'IBZ', city: 'Ibiza', name: 'Ibiza Airport', country: 'Spain' },
  { code: 'ALC', city: 'Alicante', name: 'Elche', country: 'Spain' },
  { code: 'TFS', city: 'Tenerife', name: 'South', country: 'Spain' },
  { code: 'LPA', city: 'Las Palmas', name: 'Gran Canaria', country: 'Spain' },
  { code: 'LIS', city: 'Lisbon', name: 'Humberto Delgado', country: 'Portugal' },
  { code: 'OPO', city: 'Porto', name: 'Francisco Sa Carneiro', country: 'Portugal' },
  { code: 'FAO', city: 'Faro', name: 'Faro Airport', country: 'Portugal' },
  { code: 'CDG', city: 'Paris', name: 'Charles de Gaulle', country: 'France' },
  { code: 'ORY', city: 'Paris', name: 'Orly', country: 'France' },
  { code: 'FCO', city: 'Rome', name: 'Fiumicino', country: 'Italy' },
  { code: 'MXP', city: 'Milan', name: 'Malpensa', country: 'Italy' },
  { code: 'LHR', city: 'London', name: 'Heathrow', country: 'United Kingdom' },
  { code: 'LGW', city: 'London', name: 'Gatwick', country: 'United Kingdom' },
  { code: 'STN', city: 'London', name: 'Stansted', country: 'United Kingdom' },
  { code: 'MAN', city: 'Manchester', name: 'Manchester Airport', country: 'United Kingdom' },
  { code: 'EDI', city: 'Edinburgh', name: 'Edinburgh Airport', country: 'United Kingdom' },
  { code: 'DUB', city: 'Dublin', name: 'Dublin Airport', country: 'Ireland' },
  { code: 'AMS', city: 'Amsterdam', name: 'Schiphol', country: 'Netherlands' },
  { code: 'BRU', city: 'Brussels', name: 'Zaventem', country: 'Belgium' },
  { code: 'BER', city: 'Berlin', name: 'Brandenburg', country: 'Germany' },
  { code: 'MUC', city: 'Munich', name: 'Franz Josef Strauss', country: 'Germany' },
  { code: 'FRA', city: 'Frankfurt', name: 'Frankfurt Airport', country: 'Germany' },
  { code: 'HAM', city: 'Hamburg', name: 'Fuhlsbuettel', country: 'Germany' },
  { code: 'DUS', city: 'Dusseldorf', name: 'Dusseldorf Airport', country: 'Germany' },
  { code: 'VIE', city: 'Vienna', name: 'Schwechat', country: 'Austria' },
  { code: 'ZRH', city: 'Zurich', name: 'Kloten', country: 'Switzerland' },
  { code: 'CPH', city: 'Copenhagen', name: 'Kastrup', country: 'Denmark' },
  { code: 'ARN', city: 'Stockholm', name: 'Arlanda', country: 'Sweden' },
  { code: 'OSL', city: 'Oslo', name: 'Gardermoen', country: 'Norway' },
  { code: 'HEL', city: 'Helsinki', name: 'Vantaa', country: 'Finland' },
  { code: 'WAW', city: 'Warsaw', name: 'Chopin', country: 'Poland' },
  { code: 'PRG', city: 'Prague', name: 'Vaclav Havel', country: 'Czechia' },
  { code: 'ATH', city: 'Athens', name: 'Eleftherios Venizelos', country: 'Greece' },
];
