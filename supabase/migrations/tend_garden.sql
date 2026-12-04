-- The garden friends see: a short summary of the latest plants, the decorations and what the companion
-- wears ("TULIP:45:1,DAISY:25:0;FENCE,BENCH;SANTA_HAT"), never the apps or minutes in them.
alter table tend.profiles add column if not exists garden text not null default '' check (char_length(garden) <= 1000);

create or replace function public.tend_save_garden(p_garden text)
returns void language sql security definer set search_path = '' as $$
  update tend.profiles set garden = left(coalesce(p_garden, ''), 1000), updated_at = now() where user_id = auth.uid();
$$;

-- As before, plus the garden at the end.
drop function if exists public.tend_friends();
create function public.tend_friends()
returns table (user_id uuid, name text, companion text, level int, placed text, since timestamptz, week text, week_count int, bridge boolean, layout text,
  focus_started timestamptz, focus_until timestamptz, focus_task text, last_done text, last_done_at timestamptz,
  pranks boolean, buddy_out text, buddy_in text, garden text)
language sql stable security definer set search_path = '' as $$
  select p.user_id, p.name, p.companion, case when p.share_level then p.level else 0 end, p.placed, f.created_at, p.week, p.week_count, p.bridge, p.layout,
    case when p.share_fire then p.focus_started end, case when p.share_fire and p.focus_until > now() then p.focus_until end, case when p.share_fire then p.focus_task end,
    case when p.share_done and p.last_done_at > now() - interval '2 days' then p.last_done end,
    case when p.share_done and p.last_done_at > now() - interval '2 days' then p.last_done_at end,
    p.pranks,
    (select case when b.accepted then 'yes' else 'asked' end from tend.buddies b where b.owner = auth.uid() and b.buddy = p.user_id),
    (select case when b.accepted then 'yes' else 'asked' end from tend.buddies b where b.owner = p.user_id and b.buddy = auth.uid()),
    p.garden
  from tend.friendships f
  join tend.profiles p on p.user_id = case when f.a = auth.uid() then f.b else f.a end
  where auth.uid() in (f.a, f.b)
  order by f.created_at;
$$;

revoke all on function public.tend_save_garden(text) from public, anon;
revoke all on function public.tend_friends() from public, anon;
grant execute on function public.tend_save_garden(text) to authenticated;
grant execute on function public.tend_friends() to authenticated;
