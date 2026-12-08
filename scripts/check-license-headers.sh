#!/usr/bin/env sh
# SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
# SPDX-License-Identifier: AGPL-3.0-only
#
# Fails when a tracked source file (.kt, .kts, .sh) has no SPDX licence header. Run from the repository root.
missing=$(git ls-files '*.kt' '*.kts' '*.sh' | xargs grep -L 'SPDX-License-Identifier')
if [ -n "$missing" ]; then
    echo "Missing SPDX-License-Identifier header (see CONTRIBUTING.md):"
    echo "$missing"
    exit 1
fi
echo "All source files have a licence header."
