-- Planting together: a friend's last session stays known for 4 hours after it ends (its start and end),
-- so a twinflower grows for both even when one phone slept through the other's start. Ending a session
-- now closes it (until = now) instead of forgetting it; "planting now" is still focus_until > now().
create or replace function public.tend_set_focus(p_until timestamptz, p_task text default null)
returns void language plpgsql security definer set search_path to '' as $$
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  update tend.profiles set
    focus_started = case when p_until is null then focus_started else now() end,
    focus_until = case when p_until is null then least(focus_until, now()) else least(p_until, now() + interval '4 hours') end,
    focus_task = case when p_until is null then focus_task else left(coalesce(p_task, ''), 40) end
  where user_id = auth.uid();
end $$;

create or replace function public.tend_friends()
returns table(user_id uuid, name text, companion text, level integer, placed text, since timestamptz, week text, week_count integer, bridge boolean, layout text,
              focus_started timestamptz, focus_until timestamptz, focus_task text, last_done text, last_done_at timestamptz, pranks boolean, buddy_out text, buddy_in text, garden text)
language sql stable security definer set search_path to '' as $$
  select p.user_id, p.name, p.companion, case when p.share_level then p.level else 0 end, p.placed, f.created_at, p.week, p.week_count, p.bridge, p.layout,
    case when p.share_fire and p.focus_until > now() - interval '4 hours' then p.focus_started end,
    case when p.share_fire and p.focus_until > now() - interval '4 hours' then p.focus_until end,
    case when p.share_fire and p.focus_until > now() - interval '4 hours' then p.focus_task end,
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
