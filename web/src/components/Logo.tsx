import './Logo.css'

type LogoProps = { size?: 'sm' | 'md' }

export function Logo({ size = 'md' }: LogoProps) {
  return (
    <span className={`logo logo-${size}`} role="img" aria-label="Salty">
      <span aria-hidden="true">salty</span>
      <svg className="logo-grains" viewBox="0 0 70 60" aria-hidden="true">
        <rect x="8" y="26" width="14" height="14" rx="2" transform="rotate(18 15 33)" />
        <rect x="34" y="8" width="11" height="11" rx="2" transform="rotate(-14 39 13)" />
        <rect x="46" y="34" width="8" height="8" rx="1.5" transform="rotate(30 50 38)" />
      </svg>
    </span>
  )
}
