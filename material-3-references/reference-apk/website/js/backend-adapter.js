/**
 * Drop-in Backend Adapter for Loopa Web PWA.
 * Swap these methods with your existing `supabase.js` + `api.js` (Cloudflare Worker AI proxy)
 * to connect live PostgreSQL Realtime sync and Gemini 2.5 Flash Lite semantic search.
 */

const SEED_CATALOG = [
  {
    id: 'mov_blade_runner_2049',
    title: 'Blade Runner 2049',
    mediaType: 'movie',
    releaseYear: 2017,
    creator: 'Denis Villeneuve',
    genres: ['Sci-Fi', 'Neo-Noir', 'Thriller'],
    synopsis: 'Young Blade Runner K unearths a buried secret across a rain-drenched neon dystopia.',
    runtimeMinutes: 164,
    communityScore: 8.7,
    userRating: 10,
    watchStatus: 'watching',
    seasons: [],
    personalNotes: 'Deakins cinematography + synthwave score is unmatched.',
    poster: './assets/hero-synthwave.jpg',
    aiMatchPercent: 98,
    aiReasoning: 'Dystopian neon rain, contemplative sci-fi mystery, and analog synthwave soundscapes.',
    vibeTags: ['Synthwave', 'Rainy Neon', 'Dystopian', 'Sci-Fi Noir'],
    updatedAt: Date.now(),
  },
  {
    id: 'ani_frieren',
    title: "Frieren: Beyond Journey's End",
    mediaType: 'anime',
    releaseYear: 2023,
    creator: 'Madhouse · Keiichiro Saito',
    genres: ['Fantasy', 'Adventure', 'Drama'],
    synopsis: 'After defeating the Demon King, elven mage Frieren embarks on a gentle journey to understand humanity.',
    runtimeMinutes: 24,
    communityScore: 9.4,
    userRating: 10,
    watchStatus: 'watching',
    seasons: [{
      seasonNumber: 1,
      episodes: [
        { number: 1, title: "The Journey's End", runtime: 24, synopsis: 'Fifty years pass in a blink for Frieren.', watched: true },
        { number: 2, title: "It Didn't Have to Be Magic", runtime: 24, synopsis: 'Heiter entrusts Fern to Frieren.', watched: true },
        { number: 3, title: 'Killing Magic', runtime: 24, synopsis: 'Zoltraak reawakens after eighty years.', watched: true },
        { number: 4, title: 'The Land Where Souls Rest', runtime: 24, synopsis: 'Frieren heads toward Aureole.', watched: false },
        { number: 5, title: 'Phantoms of the Dead', runtime: 24, synopsis: 'An eerie village mist conjures cherished memories.', watched: false },
        { number: 6, title: 'The Hero of the Village', runtime: 24, synopsis: 'Stark faces a scarlet dragon.', watched: false },
      ],
    }],
    personalNotes: 'Evan Call orchestral score is unforgettable.',
    poster: './assets/poster-anime.jpg',
    aiMatchPercent: 97,
    aiReasoning: 'Bittersweet nostalgic fantasy with breathtaking painterly skies and gentle philosophical pacing.',
    vibeTags: ['Cozy Fantasy', 'Floating Skies', 'Bittersweet', 'Adventure'],
    updatedAt: Date.now(),
  },
  {
    id: 'tv_tokyo_vice',
    title: 'Midnight Protocol: Shibuya',
    mediaType: 'tv',
    releaseYear: 2024,
    creator: 'Aoi Takahashi',
    genres: ['Crime', 'Mystery', 'Cyber-Noir'],
    synopsis: 'Under Tokyo elevated train tracks, an investigative journalist and detective untangle a neon memory syndicate.',
    runtimeMinutes: 52,
    communityScore: 8.9,
    userRating: 9,
    watchStatus: 'watching',
    seasons: [{
      seasonNumber: 1,
      episodes: [
        { number: 1, title: 'Rain on Track Four', runtime: 54, synopsis: 'An encrypted cassette washes up near Yurakucho.', watched: true },
        { number: 2, title: 'Amber Neon', runtime: 51, synopsis: 'A broker surfaces in a Golden Gai jazz bar.', watched: true },
        { number: 3, title: 'Ghost Frequency', runtime: 49, synopsis: 'Intercepted relays point to an abandoned tower.', watched: false },
        { number: 4, title: 'Zero Hour in Shibuya', runtime: 55, synopsis: 'A citywide blackout reshapes rival alliances.', watched: false },
      ],
    }],
    personalNotes: 'Midnight rain atmosphere is pure cinema.',
    poster: './assets/poster-thriller.jpg',
    aiMatchPercent: 96,
    aiReasoning: 'Midnight Tokyo rain noir with razor-sharp detective intrigue and cyan-coral palette.',
    vibeTags: ['Tokyo Noir', 'Midnight Rain', 'Detective', 'Thriller'],
    updatedAt: Date.now(),
  },
  {
    id: 'mov_dune_part_two',
    title: 'Dune: Part Two',
    mediaType: 'movie',
    releaseYear: 2024,
    creator: 'Denis Villeneuve',
    genres: ['Sci-Fi', 'Epic', 'Adventure'],
    synopsis: 'Paul Atreides unites with the Fremen across colossal terracotta desert dunes.',
    runtimeMinutes: 166,
    communityScore: 9.0,
    userRating: 9,
    watchStatus: 'completed',
    seasons: [],
    personalNotes: 'IMAX sound design shook the theater.',
    poster: './assets/poster-odyssey.jpg',
    aiMatchPercent: 95,
    aiReasoning: 'Monumental terracotta desert sci-fi scale, monolithic design, and haunting percussion.',
    vibeTags: ['Desert Epic', 'Monolith', 'Grand Sci-Fi'],
    updatedAt: Date.now(),
  },
  {
    id: 'ani_aether_drift',
    title: 'Aether Drift: Skyward',
    mediaType: 'anime',
    releaseYear: 2025,
    creator: 'Studio Sora',
    genres: ['Anime', 'Sci-Fi', 'Adventure'],
    synopsis: 'Aboard a crimson solar airship, a cartographer charts mythic floating archipelagos before an eternal eclipse.',
    runtimeMinutes: 25,
    communityScore: 8.8,
    userRating: null,
    watchStatus: 'plan_to_watch',
    seasons: [{
      seasonNumber: 1,
      episodes: [
        { number: 1, title: 'Compass of Clouds', runtime: 25, synopsis: 'The crimson keel lifts off.', watched: false },
        { number: 2, title: 'Emerald Cataract', runtime: 24, synopsis: 'Waterfalls pour into open starlight.', watched: false },
      ],
    }],
    personalNotes: '',
    poster: './assets/poster-anime.jpg',
    aiMatchPercent: 93,
    aiReasoning: 'Lush hand-painted sky islands, airships, and soaring golden-hour wonder.',
    vibeTags: ['Floating Skies', 'Airship', 'Whimsical'],
    updatedAt: Date.now(),
  },
  {
    id: 'tv_severance',
    title: 'Severance',
    mediaType: 'tv',
    releaseYear: 2022,
    creator: 'Dan Erickson · Ben Stiller',
    genres: ['Sci-Fi', 'Mystery', 'Psychological'],
    synopsis: 'Office workers whose memories are surgically split between work and life uncover a disturbing secret.',
    runtimeMinutes: 48,
    communityScore: 9.1,
    userRating: 10,
    watchStatus: 'completed',
    seasons: [{
      seasonNumber: 1,
      episodes: [
        { number: 1, title: 'Good News About Hell', runtime: 57, synopsis: 'Helly awakens on a conference table.', watched: true },
        { number: 2, title: 'Defiant Jazz', runtime: 49, synopsis: 'A surreal Music Dance Experience escalates tension.', watched: true },
      ],
    }],
    personalNotes: '',
    poster: './assets/poster-thriller.jpg',
    aiMatchPercent: 94,
    aiReasoning: 'Mind-bending sci-fi mystery with razor-clean retro-futurist architecture.',
    vibeTags: ['Mind-Bending', 'Mystery', 'Psychological'],
    updatedAt: Date.now(),
  },
];

export const DefaultLoopaBackendAdapter = {
  loadCatalog() {
    try {
      const raw = localStorage.getItem('loopa_m3e_catalog_v1');
      if (raw) return JSON.parse(raw);
    } catch { /* ignore */ }
    return structuredClone(SEED_CATALOG);
  },

  saveCatalog(items) {
    try {
      localStorage.setItem('loopa_m3e_catalog_v1', JSON.stringify(items));
    } catch { /* ignore */ }
  },

  async semanticVibeSearch(catalog, prompt, typeFilter) {
    await new Promise((r) => setTimeout(r, 600));
    const tokens = prompt.toLowerCase().split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    const pool = catalog.filter((i) => !typeFilter || i.mediaType === typeFilter);
    return pool
      .map((item) => {
        const corpus = `${item.title} ${item.synopsis} ${item.aiReasoning} ${item.genres.join(' ')} ${(item.vibeTags || []).join(' ')}`.toLowerCase();
        const hits = tokens.filter((t) => corpus.includes(t)).length;
        const score = Math.min(99, 76 + hits * 10 + (item.aiMatchPercent % 6));
        return { item, hits, matchPercent: score, reasoning: hits > 0 ? `Resonates with "${prompt}" — ${item.aiReasoning}` : item.aiReasoning };
      })
      .sort((a, b) => b.hits - a.hits || b.matchPercent - a.matchPercent);
  },

  suggestedVibePrompts: [
    'Dystopian neon city with synthwave rain',
    'Whimsical floating skies & bittersweet journey',
    'Mind-bending sci-fi mystery thriller',
    'Grand terracotta desert epic',
  ],
};

// Expose hook for user's live Supabase / Cloudflare Worker backend
window.LoopaBackendAdapter = window.LoopaBackendAdapter || DefaultLoopaBackendAdapter;
