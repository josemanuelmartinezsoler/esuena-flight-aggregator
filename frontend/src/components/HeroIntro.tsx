interface HeroIntroProps {
  headlineId: string;
}

export function HeroIntro({ headlineId }: HeroIntroProps) {
  return (
    <div className="hero-intro">
      <h1 id={headlineId} className="hero-intro__headline">
        Flight search
      </h1>
      <p className="hero-intro__subtitle">
        Itineraries aggregated in real time from Alpha, Beta and Gamma.
      </p>
    </div>
  );
}
