# Database scripts

## Report/demo activities

The canonical report data is `report-demo-activities.json` (60 activities,
ids 1101-1160). Registration opens at `2026-12-10 08:00 +08:00`; event times
remain between 2026-12-24 and 2027-01-27.

- MySQL: initialize a new database with `init.sql`, then run
  `report-demo-activities.sql`. Existing databases must already use the latest
  schema. The script is idempotent and updates the fixed ids when rerun.
- H2 dev profile: `dev-report-activities.sql` is loaded automatically after
  `dev-schema.sql`. Restart the backend with the `dev` profile to insert or
  update the same 60 rows.

Both SQL files are generated from the same JSON source:

```powershell
.\database\generate-report-demo-seeds.ps1
```

Do not commit a local MySQL data directory or H2 database file. Git stores the
schema and seed scripts; each running backend loads or executes them against
its configured database.
