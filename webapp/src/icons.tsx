import type { SVGProps } from 'react'

/**
 * Inline icon set for the webapp.
 *
 * One stroke-based family, drawn on a 24×24 grid with `currentColor`, so every
 * icon inherits the text colour of the control it sits in (light and dark mode
 * alike) and needs no extra asset requests. Icons are decorative: the visible
 * label next to them always carries the meaning for screen readers.
 */

export const ICONS = {
  bus:
    'M4 7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z M4 11h16 M8 19h.01 M16 19h.01',
  train:
    'M6 5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2z M6 11h12 M9 14h.01 M15 14h.01 M9 18l-2 3 M15 18l2 3',
  pin: 'M12 21s6-5.4 6-10a6 6 0 1 0-12 0c0 4.6 6 10 6 10z M12 11h.01',
  phone:
    'M6.6 3h3l1.5 4-2 1.5a12 12 0 0 0 6 6L16.6 12l4 1.5v3a2 2 0 0 1-2.2 2A16.5 16.5 0 0 1 4.6 5.2 2 2 0 0 1 6.6 3z',
  bell: 'M18 9a6 6 0 1 0-12 0c0 5-2 6-2 6h16s-2-1-2-6z M10 19a2 2 0 0 0 4 0',
  clock: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z M12 7v5l3 2',
  alert: 'M12 4l9 16H3z M12 10v4 M12 17h.01',
  walk:
    'M13.5 5.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3z M10 21l2-6-2.5-2 1-4.5 3 2 2.5.8 M9 13l-1.5 8',
  route: 'M6 20a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M18 10a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M15 7H9a3 3 0 0 0 0 6h6a3 3 0 0 1 0 6H9',
  sun: 'M12 16.5a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9z M12 2.5v2 M12 19.5v2 M4.6 4.6L6 6 M18 18l1.4 1.4 M2.5 12h2 M19.5 12h2 M4.6 19.4L6 18 M18 6l1.4-1.4',
  moon: 'M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z',
  auto: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z M12 3v18',
} as const

export type IconName = keyof typeof ICONS

interface IcoProps extends Omit<SVGProps<SVGSVGElement>, 'd'> {
  name: IconName
  size?: number
}

export function Ico({ name, size = 14, style, ...rest }: IcoProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.8}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      style={{ verticalAlign: '-0.125em', flexShrink: 0, ...style }}
      {...rest}
    >
      <path d={ICONS[name]} />
    </svg>
  )
}
