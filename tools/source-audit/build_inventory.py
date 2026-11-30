#!/usr/bin/env python3
"""Build a read-only crosswalk of YOMI's declared, profiled, and generated sources.

This script performs no network requests and never edits source definitions.
It runs in CI after :yomi-engine:check has generated the runtime source map.
"""
from __future__ import annotations

import csv
import json
from collections import Counter
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "ci-logs" / "source-audit"


def load_json(relative: str) -> Any:
    path = ROOT / relative
    if not path.is_file():
        raise SystemExit(f"Required audit input is missing: {relative}")
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        raise SystemExit(f"Cannot parse {relative}: {exc}") from exc


def duplicates(values: list[str]) -> dict[str, int]:
    counts = Counter(value for value in values if value)
    return dict(sorted((key, count) for key, count in counts.items() if count > 1))


def truth(value: Any) -> bool | None:
    if isinstance(value, bool):
        return value
    if isinstance(value, str):
        lowered = value.strip().lower()
        if lowered == "true":
            return True
        if lowered == "false":
            return False
    return None


def host(value: Any) -> str:
    if not value:
        return ""
    from urllib.parse import urlparse
    text = str(value).strip()
    parsed = urlparse(text if "://" in text else "//" + text)
    return (parsed.hostname or "").lower().removeprefix("www.")


def counts(rows: list[dict[str, Any]], key: str) -> dict[str, int]:
    values = [str(row.get(key) or "<blank>") for row in rows]
    return dict(sorted(Counter(values).items()))


def main() -> None:
    source_root = load_json("app/src/main/assets/sources.json")
    declared = source_root.get("sources") if isinstance(source_root, dict) else None
    if not isinstance(declared, list):
        raise SystemExit("sources.json must contain a 'sources' array")

    profiles = load_json("source-engine/src/main/resources/connector-profiles.json")
    if not isinstance(profiles, list):
        raise SystemExit("connector-profiles.json must be an array")

    default_root = load_json("app/src/main/assets/default-repository.json")
    default_entries = default_root.get("sources", []) if isinstance(default_root, dict) else []
    if not isinstance(default_entries, list):
        raise SystemExit("default-repository.json must contain a 'sources' array")

    static_catalogue = load_json("docs/yomi-source-catalogue.json")
    if not isinstance(static_catalogue, list):
        raise SystemExit("docs/yomi-source-catalogue.json must be an array")

    runtime_map = load_json("yomi-engine/build/selftest/source-map.json")
    if not isinstance(runtime_map, list):
        raise SystemExit("Generated runtime source-map.json must be an array")

    declared_by_id = {str(row.get("id")): row for row in declared if row.get("id")}
    profiles_by_id = {str(row.get("sourceId")): row for row in profiles if row.get("sourceId")}
    runtime_by_id = {str(row.get("sourceId")): row for row in runtime_map if row.get("sourceId")}
    static_by_id = {str(row.get("sourceId")): row for row in static_catalogue if row.get("sourceId")}

    if len(declared_by_id) != len(declared):
        raise SystemExit("sources.json contains missing or duplicate source IDs")
    if len(profiles_by_id) != len(profiles):
        raise SystemExit("connector-profiles.json contains missing or duplicate source IDs")
    if len(runtime_by_id) != len(runtime_map):
        raise SystemExit("Generated runtime source map contains missing or duplicate source IDs")

    declared_ids = set(declared_by_id)
    profile_ids = set(profiles_by_id)
    runtime_ids = set(runtime_by_id)
    static_ids = set(static_by_id)

    inventory: list[dict[str, Any]] = []
    for source_id in sorted(declared_ids | runtime_ids | static_ids):
        source = declared_by_id.get(source_id)
        profile = profiles_by_id.get(source_id)
        parser = runtime_by_id.get(source_id)
        static = static_by_id.get(source_id)
        declared_url = (source or {}).get("baseUrl") or ""
        profile_url = (profile or {}).get("site") or ""
        parser_domain = (parser or {}).get("domain") or ""
        static_domain = (static or {}).get("domain") or ""
        inventory.append({
            "sourceId": source_id,
            "name": (source or {}).get("name") or (profile or {}).get("name") or source_id,
            "baseUrl": declared_url or profile_url or ("https://" + parser_domain if parser_domain else ("https://" + static_domain if static_domain else "")),
            "declaredBaseUrl": declared_url,
            "connectorProfileSite": profile_url,
            "parserDomain": parser_domain,
            "staticDomain": static_domain,
            "declaredParserDomainMatch": (host(declared_url) == host(parser_domain)) if declared_url and parser_domain else None,
            "language": (source or {}).get("language") or (profile or {}).get("lang") or "",
            "declaredInSourcesJson": source is not None,
            "hasRuntimeParser": parser is not None,
            "parserId": parser.get("parserId") if parser else None,
            "upstreamBroken": truth(parser.get("broken")) if parser else None,
            "staticParserId": static.get("parserId") if static else None,
            "staticBroken": truth(static.get("broken")) if static else None,
            "declaredEngine": (source or {}).get("engine") or "",
            "researchStatus": (source or {}).get("researchStatus") or "",
            "researchNote": (source or {}).get("researchNote") or "",
            "legacyStatus": (source or {}).get("status") or "",
            "verified": (source or {}).get("verified"),
            "unsupported": (source or {}).get("unsupported"),
            "hasConnectorProfile": profile is not None,
            "connectorProfileType": profile.get("type") if profile else None,
            "connectorProfileHosts": profile.get("hosts", []) if profile else [],
            "alsoInStaticCatalogue": static is not None,
            "identityPresence": (
                "DECLARED_RUNTIME_STATIC" if source is not None and parser is not None and static is not None else
                "DECLARED_RUNTIME" if source is not None and parser is not None else
                "DECLARED_STATIC" if source is not None and static is not None else
                "RUNTIME_STATIC" if parser is not None and static is not None else
                "DECLARED_ONLY" if source is not None else
                "RUNTIME_ONLY" if parser is not None else "STATIC_ONLY"
            ),
        })

    OUTPUT.mkdir(parents=True, exist_ok=True)
    (OUTPUT / "source-inventory.json").write_text(
        json.dumps(inventory, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    columns = [
        "sourceId", "name", "baseUrl", "declaredBaseUrl", "connectorProfileSite", "parserDomain", "staticDomain",
        "declaredParserDomainMatch", "language", "declaredInSourcesJson",
        "hasRuntimeParser", "parserId", "upstreamBroken", "staticParserId", "staticBroken",
        "declaredEngine", "researchStatus", "researchNote", "legacyStatus",
        "verified", "unsupported", "hasConnectorProfile", "connectorProfileType",
        "connectorProfileHosts", "alsoInStaticCatalogue", "identityPresence",
    ]
    with (OUTPUT / "source-inventory.csv").open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=columns)
        writer.writeheader()
        for row in inventory:
            writer.writerow({
                **row,
                "connectorProfileHosts": ";".join(row["connectorProfileHosts"]),
            })

    source_domains = [str(row.get("baseUrl") or "") for row in declared]
    catalogue_domains = [str(row.get("domain") or "") for row in static_catalogue]
    runtime_domains = [str(row.get("domain") or "") for row in runtime_map]
    static_parser_by_id = {str(row.get("parserId")): row for row in static_catalogue if row.get("parserId")}
    runtime_parser_by_id = {str(row.get("parserId")): row for row in runtime_map if row.get("parserId")}
    static_parser_ids = set(static_parser_by_id)
    runtime_parser_ids = set(runtime_parser_by_id)
    parser_mismatches = []
    for parser_id in sorted(static_parser_ids & runtime_parser_ids):
        old = static_parser_by_id[parser_id]
        new = runtime_parser_by_id[parser_id]
        if old.get("domain") != new.get("domain"):
            parser_mismatches.append({
                "parserId": parser_id, "staticSourceId": old.get("sourceId"),
                "runtimeSourceId": new.get("sourceId"),
                "staticDomain": old.get("domain"), "runtimeDomain": new.get("domain"),
            })

    profile_mismatches = sorted(
        source_id for source_id in profile_ids
        if source_id not in declared_by_id
        or profiles_by_id[source_id].get("type") != declared_by_id[source_id].get("engine")
    )

    summary = {
        "schemaVersion": 1,
        "counts": {
            "declaredSources": len(declared),
            "connectorProfiles": len(profiles),
            "defaultRepositoryEntries": len(default_entries),
            "staticCatalogueEntries": len(static_catalogue),
            "runtimeParserEntries": len(runtime_map),
            "staticParserIds": len(static_parser_ids),
            "runtimeParserIds": len(runtime_parser_ids),
            "parserIdsPresentInBoth": len(static_parser_ids & runtime_parser_ids),
            "staticParserIdsMissingFromRuntime": len(static_parser_ids - runtime_parser_ids),
            "runtimeParserIdsMissingFromStatic": len(runtime_parser_ids - static_parser_ids),
            "mergedCoreSourceIds": len(declared_ids | runtime_ids),
            "auditCrosswalkRows": len(declared_ids | runtime_ids | static_ids),
            "staticOnlyIds": len(static_ids - declared_ids - runtime_ids),
            "declaredRuntimeAndStaticIds": len(declared_ids & runtime_ids & static_ids),
            "declaredSourceIdsMappedToRuntimeParser": len(declared_ids & runtime_ids),
            "declaredSourceIdsWithoutRuntimeParser": len(declared_ids - runtime_ids),
            "profileIdsMappedToRuntimeParser": len(profile_ids & runtime_ids),
            "profileIdsWithoutRuntimeParser": len(profile_ids - runtime_ids),
            "staticCatalogueIdsMissingFromRuntime": len(static_ids - runtime_ids),
            "runtimeIdsMissingFromStaticCatalogue": len(runtime_ids - static_ids),
            "runtimeBroken": sum(truth(row.get("broken")) is True for row in runtime_map),
            "runtimeNotMarkedBroken": sum(truth(row.get("broken")) is False for row in runtime_map),
            "verifiedTrue": sum(row.get("verified") is True for row in declared),
            "legacyStatusWorking": sum(row.get("status") == "working" for row in declared),
            "unsupportedTrue": sum(row.get("unsupported") is True for row in declared),
        },
        "declaredResearchStatusCounts": counts(declared, "researchStatus"),
        "declaredEngineCounts": counts(declared, "engine"),
        "connectorProfileTypeCounts": counts(profiles, "type"),
        "defaultRepositoryEngineCounts": counts(default_entries, "engine"),
        "duplicateIds": {
            "declaredSources": duplicates([str(row.get("id") or "") for row in declared]),
            "connectorProfiles": duplicates([str(row.get("sourceId") or "") for row in profiles]),
            "staticCatalogue": duplicates([str(row.get("sourceId") or "") for row in static_catalogue]),
            "runtimeSourceMap": duplicates([str(row.get("sourceId") or "") for row in runtime_map]),
        },
        "duplicateDomains": {
            "declaredBaseUrls": duplicates(source_domains),
            "staticCatalogueDomains": duplicates(catalogue_domains),
            "runtimeParserDomains": duplicates(runtime_domains),
        },
        "profileDeclarationMismatches": profile_mismatches,
        "profileIdsWithoutRuntimeParser": sorted(profile_ids - runtime_ids),
        "staticOnlyRows": [row for row in inventory if row["identityPresence"] == "STATIC_ONLY"],
        "staticParserIdsMissingFromRuntime": sorted(static_parser_ids - runtime_parser_ids),
        "runtimeParserIdsMissingFromStatic": sorted(runtime_parser_ids - static_parser_ids),
        "parserDomainMismatchesForSharedParserIds": parser_mismatches,
        "declaredParserDomainMismatches": [
            {"sourceId": row["sourceId"], "declaredBaseUrl": row["declaredBaseUrl"], "parserDomain": row["parserDomain"]}
            for row in inventory if row["declaredParserDomainMatch"] is False
        ],
        "parserIdentitySourceIdChanges": [
            {"parserId": static_by_id[sid].get("parserId"), "staticSourceId": sid,
             "runtimeSourceId": next((rid for rid, parser in runtime_by_id.items()
                                      if parser.get("parserId") == static_by_id[sid].get("parserId")), None),
             "staticDomain": static_by_id[sid].get("domain")}
            for sid in sorted(static_ids)
            if static_by_id[sid].get("parserId") in {row.get("parserId") for row in runtime_map}
            and next((rid for rid, parser in runtime_by_id.items()
                      if parser.get("parserId") == static_by_id[sid].get("parserId")), None) != sid
        ],
        "declaredSourceIdsWithoutRuntimeParser": sorted(declared_ids - runtime_ids),
        "staticCatalogueIdsMissingFromRuntime": sorted(static_ids - runtime_ids),
        "runtimeIdsMissingFromStaticCatalogue": sorted(runtime_ids - static_ids),
        "notes": [
            "This is a static crosswalk; it performs no live network checks.",
            "Upstream broken flags are parser-maintenance metadata, not live domain availability results.",
            "A runtime parser registration is not proof of successful Android/device use.",
            "Static-catalogue-only IDs are retained in the crosswalk; they are not automatically retired.",
            "Declared base URL versus parser domain differences require evidence-based review, not automatic URL replacement.",
            "The Java profile-to-runtime overlap is based on the generated parser source map; the full Android startup path still requires device-level confirmation.",
        ],
    }
    (OUTPUT / "source-inventory-summary.json").write_text(
        json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(summary["counts"], ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
