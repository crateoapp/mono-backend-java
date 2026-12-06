"""Fails the build when overall test coverage in a JaCoCo CSV report drops below the given minimums.

Usage: check_coverage.py <jacoco.csv> <min line %> <min branch %>

Sums every class row of the report (the whole reactor when given crateo-app's aggregate report). Reads the CSV
rather than the XML report so no XML parser is involved.
"""

import csv
import sys

LINE = "LINE"
BRANCH = "BRANCH"
MISSED_SUFFIX = "_MISSED"
COVERED_SUFFIX = "_COVERED"
PERCENT = 100.0
EXIT_OK = 0
EXIT_FAILED = 1
EXIT_USAGE = 2
EXPECTED_ARGS = 4


def totals(report_path, counter_types):
    """Returns {counter_type: (missed, covered)} summed over every row of the CSV report."""
    sums = {counter_type: [0, 0] for counter_type in counter_types}
    with open(report_path, newline="", encoding="utf-8") as report:
        for row in csv.DictReader(report):
            for counter_type in counter_types:
                sums[counter_type][0] += int(row[counter_type + MISSED_SUFFIX])
                sums[counter_type][1] += int(row[counter_type + COVERED_SUFFIX])
    return {counter_type: tuple(values) for counter_type, values in sums.items()}


def percentage(missed, covered):
    """Returns the covered percentage; an empty report counts as fully covered."""
    total = missed + covered
    return PERCENT if total == 0 else covered * PERCENT / total


def main(argv):
    """Checks line and branch coverage against the minimums and returns the process exit code."""
    if len(argv) != EXPECTED_ARGS:
        print(__doc__, file=sys.stderr)
        return EXIT_USAGE
    minimums = {LINE: float(argv[2]), BRANCH: float(argv[3])}
    failed = False
    for counter_type, (missed, covered) in totals(argv[1], minimums.keys()).items():
        actual = percentage(missed, covered)
        ok = actual >= minimums[counter_type]
        failed = failed or not ok
        print(f"{counter_type:<6} coverage {actual:6.2f}%  (minimum {minimums[counter_type]:.2f}%)  "
              f"{'OK' if ok else 'FAILED'}")
    return EXIT_FAILED if failed else EXIT_OK


if __name__ == "__main__":
    sys.exit(main(sys.argv))
