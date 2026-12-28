# News topics: design

Status: approved in conversation 2026-12-28.

## What people see

```
[All] [● OC] [● OT] [● OCA] …            ⇅
[All topics] [Church life] [Theology] …
Updated 2 hours ago
```

- A second row of chips: Church life, World Orthodoxy, Statements, Saints & feasts,
  Theology, Ecumenism, Humanitarian, then Unlabeled. Pick one or more; the choice is
  remembered. "Clear filters" clears it too.
- Outlet and topic combine: OCA plus Theology shows only OCA's theology posts.
- A post can have several topics and shows under each. Cards name them after the outlet.
  A post with none is "Unlabeled": it gets that chip, and nothing extra on its card.
- Like outlets, a topic with no posts gets no chip unless it's picked. The row is hidden
  while the saved news predates topics.

## How posts get topics

- `news/topics.json` lists the topics and which outlet tag means which topic. Tags match
  whole, ignoring case; `prefixes` matches how a tag starts ("Patriarchate of …").
- A source may set `topic` in `sources.json`, used when none of a post's tags match. For
  outlets whose tags say nothing: IOCC (Humanitarian), Eastern American Diocese (Church
  life).
- The job publishes each post's raw `tags` and works out `topics` again on every run, so
  a changed rule also relabels posts we already have. No app update is needed.
- Posts published before tags were kept have none, so the job asks each outlet for its
  full feed once instead of accepting "not modified".

## Approaches

Measured on 132 real posts from all nine outlets.

- **Outlets' own tags (chosen):** 31 unlabeled, 20 of them from the Assembly of Bishops,
  which doesn't tag. Predictable.
- **Tags plus headline words:** fewer unlabeled, but wrong guesses.
- **AI labeling:** not tested. Needs a paid service and a key.

World Orthodoxy was added because news of other churches fit no other topic; without it,
44 were unlabeled.

## Known limits

- Ecumenism matched 2 posts, so it will often be nearly empty.
- New tags an outlet invents stay unlabeled until someone adds them.
