# Keeps the components that come with the library: everything that can be reached from it without passing an optional dependency. The list marks only the
# dependency itself as optional, and not what it brings along.
(.components | map({key: ."bom-ref", value: .scope}) | from_entries) as $scopes
| (.dependencies | map({key: .ref, value: (.dependsOn // [])}) | from_entries) as $next
| def reachable:
    . as $known
    | ($known + [$known[] | $next[.][]? | select($scopes[.] != "optional")] | unique) as $more
    | if ($more | length) == ($known | length) then $known else ($more | reachable) end;
  ([.metadata.component."bom-ref"] | reachable | map({key: ., value: true}) | from_entries) as $kept
| .components |= map(select($kept[."bom-ref"]))
| if .components == [] then error("The list has no components that come with the library") else . end
