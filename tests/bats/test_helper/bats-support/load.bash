# bats-support - Supporting library for Bats test helpers
# This is a minimal version for our testing needs

# Load bats-support if available, otherwise provide minimal functions
if command -v bats-support >/dev/null 2>&1; then
    load bats-support
else
    # Minimal implementation of common bats-support functions
    assert_success() {
        if [ "$status" -ne 0 ]; then
            echo "Expected success, but command failed with status $status"
            echo "Output: $output"
            return 1
        fi
    }
    
    assert_failure() {
        if [ "$status" -eq 0 ]; then
            echo "Expected failure, but command succeeded"
            echo "Output: $output"
            return 1
        fi
    }
    
    assert_output() {
        local expected="$1"
        if [[ "$output" != *"$expected"* ]]; then
            echo "Expected output to contain: $expected"
            echo "Actual output: $output"
            return 1
        fi
    }
    
    assert_line() {
        local expected="$1"
        local found=0
        while IFS= read -r line; do
            if [[ "$line" == *"$expected"* ]]; then
                found=1
                break
            fi
        done <<< "$output"
        
        if [ $found -eq 0 ]; then
            echo "Expected line containing: $expected"
            echo "Actual output: $output"
            return 1
        fi
    }
fi
