/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        ink: {
          DEFAULT: '#14201e',
          soft: '#2a3734',
          muted: '#5c6a66',
        },
        paper: {
          DEFAULT: '#f7f6f1',
          deep: '#eeece4',
          card: '#fffdf8',
        },
        line: {
          DEFAULT: '#d9d6ca',
          strong: '#b9b5a6',
        },
        teal: {
          DEFAULT: '#0f766e',
          deep: '#0b5c56',
          soft: '#d9efeb',
        },
        amber: {
          DEFAULT: '#b45309',
          soft: '#f6e6d2',
        },
        rust: {
          DEFAULT: '#a9442e',
          soft: '#f4ded8',
        },
      },
      fontFamily: {
        sans: ['"IBM Plex Sans"', 'system-ui', 'sans-serif'],
        mono: ['"IBM Plex Mono"', 'ui-monospace', 'monospace'],
      },
      letterSpacing: {
        tightest: '-0.04em',
      },
      boxShadow: {
        panel: '0 1px 0 rgba(20, 32, 30, 0.04), 0 12px 32px -24px rgba(20, 32, 30, 0.28)',
      },
      keyframes: {
        rise: {
          '0%': { opacity: '0', transform: 'translateY(8px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
      },
      animation: {
        rise: 'rise 320ms ease-out both',
      },
    },
  },
  plugins: [],
};
