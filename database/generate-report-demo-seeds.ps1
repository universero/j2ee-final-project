[CmdletBinding()]
param(
    [string]$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
)

$ErrorActionPreference = 'Stop'
$sourcePath = Join-Path $PSScriptRoot 'report-demo-activities.json'
$mysqlPath = Join-Path $PSScriptRoot 'report-demo-activities.sql'
$h2Path = Join-Path $RepoRoot 'backend/src/main/resources/dev-report-activities.sql'

function Quote-Sql([object]$Value) {
    if ($null -eq $Value) { return 'NULL' }
    return "'" + ([string]$Value).Replace("'", "''") + "'"
}

function Format-LocalTimestamp([string]$Value) {
    return [DateTimeOffset]::Parse($Value).ToString(
        'yyyy-MM-dd HH:mm:ss.fff',
        [Globalization.CultureInfo]::InvariantCulture
    )
}

function Write-Utf8NoBom([string]$Path, [string[]]$Lines) {
    $content = ($Lines -join "`n") + "`n"
    [IO.File]::WriteAllText($Path, $content, [Text.UTF8Encoding]::new($false))
}

$activities = @(Get-Content -Raw -LiteralPath $sourcePath -Encoding UTF8 | ConvertFrom-Json)
if ($activities.Count -ne 60) {
    throw "Expected 60 report activities, found $($activities.Count)."
}

$required = @(
    'id', 'title', 'titleFont', 'coverUrl', 'categoryId', 'campus', 'department',
    'location', 'organizerName', 'summary', 'description', 'registrationStart',
    'registrationEnd', 'startTime', 'endTime', 'capacity', 'publishStatus', 'createdBy'
)
$allowedCategories = @(101, 102, 103, 104, 201, 202, 203, 301, 302, 401, 402)
$allowedCampuses = @('普陀校区', '闵行校区', '临港校区')
$ids = [Collections.Generic.HashSet[long]]::new()
$titles = [Collections.Generic.HashSet[string]]::new()

foreach ($activity in $activities) {
    foreach ($field in $required) {
        if (-not $activity.PSObject.Properties.Name.Contains($field) -or
            [string]::IsNullOrWhiteSpace([string]$activity.$field)) {
            throw "Activity '$($activity.title)' is missing '$field'."
        }
    }
    if (-not $ids.Add([long]$activity.id)) { throw "Duplicate id $($activity.id)." }
    if (-not $titles.Add([string]$activity.title)) { throw "Duplicate title '$($activity.title)'." }
    if ([int]$activity.categoryId -notin $allowedCategories) {
        throw "Unsupported category $($activity.categoryId)."
    }
    if ([string]$activity.campus -notin $allowedCampuses) {
        throw "Unsupported campus '$($activity.campus)'."
    }
    $registrationStart = [DateTimeOffset]::Parse($activity.registrationStart)
    $registrationEnd = [DateTimeOffset]::Parse($activity.registrationEnd)
    $start = [DateTimeOffset]::Parse($activity.startTime)
    $end = [DateTimeOffset]::Parse($activity.endTime)
    if (-not ($registrationStart -lt $registrationEnd -and
              $registrationEnd -le $start -and $start -lt $end)) {
        throw "Invalid time order for '$($activity.title)'."
    }
}

$columns = @(
    'id', 'title_font', 'title', 'cover_url', 'category_id', 'campus', 'department',
    'location', 'organizer_name', 'summary', 'description', 'registration_start',
    'registration_end', 'start_time', 'end_time', 'capacity', 'publish_status',
    'view_count', 'created_by'
)

$rows = foreach ($activity in $activities) {
    $values = @(
        [string][long]$activity.id,
        (Quote-Sql $activity.titleFont),
        (Quote-Sql $activity.title),
        (Quote-Sql $activity.coverUrl),
        [string][int]$activity.categoryId,
        (Quote-Sql $activity.campus),
        (Quote-Sql $activity.department),
        (Quote-Sql $activity.location),
        (Quote-Sql $activity.organizerName),
        (Quote-Sql $activity.summary),
        (Quote-Sql $activity.description),
        (Quote-Sql (Format-LocalTimestamp $activity.registrationStart)),
        (Quote-Sql (Format-LocalTimestamp $activity.registrationEnd)),
        (Quote-Sql (Format-LocalTimestamp $activity.startTime)),
        (Quote-Sql (Format-LocalTimestamp $activity.endTime)),
        [string][int]$activity.capacity,
        (Quote-Sql $activity.publishStatus),
        '0',
        [string][long]$activity.createdBy
    )
    '  (' + ($values -join ', ') + ')'
}

$categoryRows = @(
    "  (100, '交流体验', NULL, 1)",
    "  (101, '讲座', 100, 1)",
    "  (102, '嘉宾见面会', 100, 2)",
    "  (103, '主创交流', 100, 3)",
    "  (104, '文艺体验', 100, 4)",
    "  (200, '竞赛', NULL, 2)",
    "  (201, '学科竞赛', 200, 1)",
    "  (202, '体育竞赛', 200, 2)",
    "  (203, '文艺竞赛', 200, 3)",
    "  (300, '实践服务', NULL, 3)",
    "  (301, '志愿服务', 300, 1)",
    "  (302, '社会实践', 300, 2)",
    "  (400, '校内兼职', NULL, 4)",
    "  (401, '勤工助学', 400, 1)",
    "  (402, '临时活动协助', 400, 2)"
)

$mysql = @(
    '-- Actiful report/demo activity seed data for MySQL 8.',
    '-- Prerequisite: run database/init.sql for a new database, or apply the latest schema first.',
    '-- Idempotent: rerunning updates ids 1101-1160 instead of creating duplicates.',
    'SET NAMES utf8mb4;',
    'START TRANSACTION;',
    '',
    'INSERT INTO activity_categories (id, name, parent_id, sort_order)',
    'VALUES',
    (($categoryRows -join ",`n") + "`nON DUPLICATE KEY UPDATE`n  name = VALUES(name), parent_id = VALUES(parent_id), sort_order = VALUES(sort_order);"),
    '',
    ('INSERT INTO activities (' + ($columns -join ', ') + ')'),
    'VALUES',
    (($rows -join ",`n") + "`nON DUPLICATE KEY UPDATE`n" +
        (($columns | Where-Object { $_ -ne 'id' } | ForEach-Object { "  $_ = VALUES($_)" }) -join ",`n") + ';'),
    '',
    'COMMIT;',
    '',
    '-- Verification: both queries should return 60 before the first event closes.',
    'SELECT COUNT(*) AS report_activity_count FROM activities WHERE id BETWEEN 1101 AND 1160;',
    'SELECT COUNT(*) AS currently_searchable_count FROM activities',
    "WHERE id BETWEEN 1101 AND 1160 AND publish_status = 'published'",
    '  AND registration_start <= CURRENT_TIMESTAMP AND registration_end > CURRENT_TIMESTAMP',
    '  AND start_time > CURRENT_TIMESTAMP;'
)
Write-Utf8NoBom $mysqlPath $mysql

$h2 = @(
    '-- Actiful report/demo activity seed data for the H2 dev profile.',
    '-- This file mirrors database/report-demo-activities.sql and is safe to rerun.',
    '',
    'ALTER TABLE activity_categories ADD COLUMN IF NOT EXISTS parent_id BIGINT NULL;',
    'ALTER TABLE activity_categories ADD COLUMN IF NOT EXISTS sort_order INT NOT NULL DEFAULT 0;',
    "ALTER TABLE activities ADD COLUMN IF NOT EXISTS department VARCHAR(200) NOT NULL DEFAULT '';",
    "ALTER TABLE activities ADD COLUMN IF NOT EXISTS organizer_name VARCHAR(200) NOT NULL DEFAULT '';",
    "ALTER TABLE activities ADD COLUMN IF NOT EXISTS description CLOB NOT NULL DEFAULT '';",
    'ALTER TABLE activities ADD COLUMN IF NOT EXISTS view_count INT NOT NULL DEFAULT 0;',
    '',
    'MERGE INTO activity_categories (id, name, parent_id, sort_order) KEY(id) VALUES',
    (($categoryRows -join ",`n") + ';'),
    '',
    ('MERGE INTO activities (' + ($columns -join ', ') + ') KEY(id) VALUES'),
    (($rows -join ",`n") + ';')
)
Write-Utf8NoBom $h2Path $h2

Write-Host "Generated $mysqlPath"
Write-Host "Generated $h2Path"
