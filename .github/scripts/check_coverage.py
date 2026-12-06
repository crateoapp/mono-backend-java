"""Fails the build when overall test coverage in a JaCoCo XML report drops below the given minimums.

Usage: check_coverage.py <jacoco.xml> <min line %> <min branch %>

Reads only the report-level counters (the whole reactor when given crateo-app's aggregate report).
"""

import sys
import xml.etree.ElementTree as ElementTree

LINE = "LINE"
BRANCH = "BRANCH"
PERCENT = 100.0
EXIT_FAILED = 1
EXIT_USAGE = 2
EXPECTED_ARGS = 4


def coverage(report, counter_type):
    """Returns the covered percentage of counter_type in the report's top-level counters."""
    for counter in report.findall("counter"):
        if counter.get("type") == counter_type:
            missed = int(counter.get("missed"))
            covered = int(counter.get("covered"))
            total = missed + covered
            return PERCENT if total == 0 else covered * PERCENT / total
    return PERCENT


def main(argv):
    """Checks line and branch coverage against the minimums and returns the process exit code."""
    if len(argv) != EXPECTED_ARGS:
        print(__doc__, file=sys.stderr)
        return EXIT_USAGE
    report = ElementTree.parse(argv[1]).getroot()
    failed = False
    for counter_type, minimum in ((LINE, float(argv[2])), (BRANCH, float(argv[3]))):
        actual = coverage(report, counter_type)
        ok = actual >= minimum
        failed = failed or not ok
        print(f"{counter_type:<6} coverage {actual:6.2f}%  (minimum {minimum:.2f}%)  {'OK' if ok else 'FAILED'}")
    return EXIT_FAILED if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
