-- Audit fixes: server-side updated_at trigger, cascade delete FK, and strict RLS policies

-- 1. Server-side updated_at trigger function
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = ''
AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS set_updated_at ON public.media_items;
CREATE TRIGGER set_updated_at
  BEFORE UPDATE ON public.media_items
  FOR EACH ROW
  EXECUTE FUNCTION public.set_updated_at();

DROP TRIGGER IF EXISTS set_updated_at ON public.collections;
CREATE TRIGGER set_updated_at
  BEFORE UPDATE ON public.collections
  FOR EACH ROW
  EXECUTE FUNCTION public.set_updated_at();

-- 2. ON DELETE CASCADE foreign key from watched_episodes to media_items
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'watched_episodes_media_item_fkey'
      AND conrelid = 'public.watched_episodes'::regclass
  ) THEN
    ALTER TABLE public.watched_episodes
      ADD CONSTRAINT watched_episodes_media_item_fkey
      FOREIGN KEY (user_id, media_id, media_type)
      REFERENCES public.media_items(user_id, id, media_type)
      ON DELETE CASCADE;
  END IF;
END
$$;

-- 3. Enable RLS and enforce authenticated user ownership policies
ALTER TABLE public.media_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.watched_episodes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.collections ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can manage their own media_items" ON public.media_items;
CREATE POLICY "Users can manage their own media_items"
  ON public.media_items
  FOR ALL
  TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can manage their own watched_episodes" ON public.watched_episodes;
CREATE POLICY "Users can manage their own watched_episodes"
  ON public.watched_episodes
  FOR ALL
  TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can manage their own collections" ON public.collections;
CREATE POLICY "Users can manage their own collections"
  ON public.collections
  FOR ALL
  TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);
