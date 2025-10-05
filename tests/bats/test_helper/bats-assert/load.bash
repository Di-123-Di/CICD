# bats-assert - Assertion library for Bats
# This is a minimal version for our testing needs

# Load bats-assert if available, otherwise provide minimal functions
if command -v bats-assert >/dev/null 2>&1; then
    load bats-assert
else
    # Override assert_output to handle --partial flag
    assert_output() {
        local expected="$1"
        if [[ "$output" != *"$expected"* ]]; then
            echo "Expected output to contain: $expected"
            echo "Actual output: $output"
            return 1
        fi
    }
    
    # Handle --partial flag specifically
    assert_output --partial() {
        local expected="$1"
        if [[ "$output" != *"$expected"* ]]; then
            echo "Expected output to contain: $expected"
            echo "Actual output: $output"
            return 1
        fi
    }
    # Minimal implementation of common bats-assert functions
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
