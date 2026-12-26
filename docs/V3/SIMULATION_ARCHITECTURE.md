# Match recording

Calendar.advance takes an immutable snapshot. It creates each fixture once, uses the manager's saved orders and deterministic opposing game plans, then resolves both games. Match.kt derives match-v1 from seed, year, week, title and club IDs. Background play retains scores and plans. Replay invokes the same resolver with logging enabled and checks the result against the saved score. The viewer consumes Beat events without affecting simulation. There is no separate random animation result.

Team slot 0–5 belongs to home and 6–11 to away. MOBA display scores count kills and the final Heart event determines the winner. FPS display scores count rounds. Actors, victims and assists index the ordered roster for that match. Before adding growth or transfers, persist a compact versioned match-input snapshot with exact player IDs, skills and balance parameters. Retain a v1 reader and resolver. Comparing the score alone cannot detect event drift.
