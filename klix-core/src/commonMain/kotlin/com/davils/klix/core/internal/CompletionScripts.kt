/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.davils.klix.core.internal

import com.davils.klix.core.Shell

private const val NAME: String = "%NAME%"
private const val FUNCTION: String = "%FUNCTION%"

private val bashScript: String = $$"""
    |# Bash completion of %NAME%, written by klix.
    |_%FUNCTION%_plain() {
    |    local raw=$1 char before='' i
    |    REPLY='' cut='' quote=''
    |    for ((i = 0; i < ${#raw}; i++)); do
    |        char=${raw:i:1}
    |        if [[ $char == "$quote" ]]; then
    |            quote='' cut=$before
    |        elif [[ $char == \\ && $quote != \' ]]; then
    |            i=$((i + 1))
    |            if [[ $quote == \" && ${raw:i:1} != [\"\\\$\`] ]]; then REPLY+=\\; fi
    |            REPLY+=${raw:i:1}
    |        elif [[ -z $quote && $char == [\"\'] ]]; then
    |            quote=$char before=$cut cut=$REPLY
    |        else
    |            REPLY+=$char
    |            if [[ -z $quote && -n $breaks && $char == ["$breaks"] ]]; then cut=$REPLY; fi
    |        fi
    |    done
    |}
    |_%FUNCTION%_offer() {
    |    local candidate=${1#"$cut"}
    |    if [[ -z $is_path && -z $quote && -n $candidate ]]; then
    |        printf -v candidate '%q' "$candidate"
    |    elif [[ -z $is_path && $candidate == *[\"\'\\\`\$!]* ]]; then
    |        return 0
    |    fi
    |    COMPREPLY+=("$candidate")
    |}
    |_%FUNCTION%_paths() {
    |    local typed=$1 home='' candidate
    |    if [[ -z $quote && $typed == \~/* ]]; then
    |        home=$HOME
    |        typed=$home${typed:1}
    |    fi
    |    for candidate in "$typed"*; do
    |        [[ -e $candidate || -L $candidate ]] || continue
    |        [[ $action == file || -d $candidate ]] || continue
    |        if [[ -n $home ]]; then candidate=\~${candidate#"$home"}; fi
    |        _%FUNCTION%_offer "$prefix$candidate"
    |    done
    |}
    |_%FUNCTION%_complete() {
    |    local line=${COMP_LINE:0:COMP_POINT} breaks=${COMP_WORDBREAKS//[^=:@]/}
    |    local REPLY='' cut='' quote='' is_path='' word candidate directive='' action='' prefix='' i
    |    local -a words=()
    |    COMPREPLY=()
    |    for ((i = 0; i <= COMP_CWORD; i++)); do
    |        word=${COMP_WORDS[i]}
    |        if ((i == 0)) || [[ $line == [[:space:]]* ]]; then
    |            line=${line#"${line%%[![:space:]]*}"}
    |            words+=("")
    |        fi
    |        if ((${#word} > ${#line})); then word=$line; fi
    |        words[${#words[@]}-1]+=$word
    |        line=${line#"$word"}
    |    done
    |    for ((i = 0; i < ${#words[@]}; i++)); do
    |        _%FUNCTION%_plain "${words[i]}"
    |        words[i]=$REPLY
    |    done
    |    while IFS= read -r candidate; do
    |        if [[ -z $directive ]]; then
    |            directive=$candidate
    |        else
    |            _%FUNCTION%_offer "${candidate%%$'\t'*}"
    |        fi
    |    done < <(command %NAME% __complete "${words[@]:1}" 2>/dev/null </dev/null)
    |    case $directive in
    |        files) action=file ;;
    |        directories) action=directory ;;
    |        hosts) action=hostname ;;
    |        users) action=user ;;
    |        *) return 0 ;;
    |    esac
    |    if [[ $REPLY == --*=* ]]; then prefix=${REPLY%%=*}=; fi
    |    if [[ $action == file || $action == directory ]] && compopt -o filenames 2>/dev/null; then is_path=1; fi
    |    if [[ $action == file || $action == directory ]]; then
    |        _%FUNCTION%_paths "${REPLY#"$prefix"}"
    |    elif [[ $REPLY != *[\$\`]* ]]; then
    |        while IFS= read -r candidate; do
    |            _%FUNCTION%_offer "$prefix$candidate"
    |        done < <(compgen -A "$action" -- "${REPLY#"$prefix"}")
    |    fi
    |}
    |complete -F _%FUNCTION%_complete %NAME%
    |
""".trimMargin()

private val zshScript: String = $$"""
    |#compdef %NAME%
    |# Zsh completion of %NAME%, written by klix.
    |_%FUNCTION%() {
    |    local -a before lines candidates shown
    |    local line
    |    if (( CURRENT > 2 )); then before=("${(@Q)words[2,CURRENT-1]}"); fi
    |    lines=("${(@f)$(command %NAME% __complete "${before[@]}" "${(Q)PREFIX}" 2>/dev/null </dev/null)}")
    |    for line in "${(@)lines[2,-1]}"; do
    |        [[ -n $line ]] || continue
    |        candidates+=("${line%%$'\t'*}")
    |        shown+=("${line/$'\t'/  -- }")
    |    done
    |    if (( ${#candidates} )); then compadd -l -d shown -a candidates; fi
    |    if [[ ${lines[1]} != none && $PREFIX == --*=* ]]; then compset -P 1 '*='; fi
    |    case ${lines[1]} in
    |        files) _files ;;
    |        directories) _files -/ ;;
    |        hosts) _hosts ;;
    |        users) _users ;;
    |    esac
    |}
    |if [[ ${funcstack[1]} == _%FUNCTION% ]]; then
    |    _%FUNCTION% "$@"
    |else
    |    compdef _%FUNCTION% %NAME%
    |fi
    |
""".trimMargin()

private val fishScript: String = $$"""
    |# Fish completion of %NAME%, written by klix.
    |function __%FUNCTION%_complete
    |    set -l words (commandline -opc)
    |    set -l current (commandline -ct)
    |    set -l plain (string unescape -- "$current" 2>/dev/null); and set current $plain
    |    set -e words[1]
    |    set -l lines (command %NAME% __complete $words "$current" 2>/dev/null </dev/null)
    |    set -l directive $lines[1]
    |    set -e lines[1]
    |    if test (count $lines) -gt 0
    |        printf '%s\n' $lines
    |    end
    |    set -l prefix (string match -r -- '^--[^=]*=' "$current")
    |    set -l value (string replace -r -- '^--[^=]*=' '' "$current")
    |    set -l found
    |    switch "$directive"
    |        case files
    |            set found (__fish_complete_path "$value")
    |        case directories
    |            set found (__fish_complete_directories "$value")
    |        case hosts
    |            set found (__fish_print_hostnames)
    |        case users
    |            set found (__fish_complete_users)
    |    end
    |    for one in $found
    |        printf '%s%s\n' "$prefix" $one
    |    end
    |end
    |complete -c %NAME% -f -a '(__%FUNCTION%_complete)'
    |
""".trimMargin()

private val scripts: Map<Shell, String> =
    mapOf(Shell.BASH to bashScript, Shell.ZSH to zshScript, Shell.FISH to fishScript)

internal fun completionScript(name: String, shell: Shell): String {
    val named = scripts.getValue(shell).replace(oldValue = NAME, newValue = name)
    return named.replace(oldValue = FUNCTION, newValue = name.replace(oldChar = '-', newChar = '_'))
}
