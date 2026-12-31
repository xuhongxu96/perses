/*
 * Copyright (C) 2018-2026 University of Waterloo.
 *
 * This file is part of Perses.
 *
 * Perses is free software; you can redistribute it and/or modify it under the
 * terms of the GNU General Public License as published by the Free Software
 * Foundation; either version 3, or (at your option) any later version.
 *
 * Perses is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE.  See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with
 * Perses; see the file LICENSE.  If not see <http://www.gnu.org/licenses/>.
 */
package org.perses.mimir.lsp

import org.perses.reduction.semantics.SemanticTokenType
import java.nio.file.Path
import kotlin.io.path.extension

/**
 * What differs between language servers behind the same protocol. Supporting another language
 * server means adding a profile here and a command-line flag for its command.
 */
enum class LanguageServerProfile(
  val languageId: String,
  /**
   * The protocol leaves it to the server whether a defining occurrence is tagged "definition" or
   * "declaration". clangd separates the two; gopls only emits "definition", and JDT LS and
   * rust-analyzer only emit "declaration".
   */
  val treatsDeclarationAsDefinition: Boolean,
  /**
   * rust-analyzer answers requests before its analysis is ready, with syntax-only tokens and empty
   * reference lists, which is indistinguishable from a program without any references.
   */
  val reportsReadinessViaServerStatus: Boolean = false,
  /**
   * JDT LS reports a call as a reference to every method in the override hierarchy of its target, so
   * a call of `ArrayList.size` in one class counts as a use of the unrelated `size` of another one.
   * gopls does the same between an interface and the types that implement it.
   */
  val reportsReferencesForOverrideHierarchy: Boolean = false,
  additionalTokenTypes: Set<SemanticTokenType> = emptySet(),
) {
  C(languageId = "c", treatsDeclarationAsDefinition = false),
  CPP(languageId = "cpp", treatsDeclarationAsDefinition = false),
  JAVA(
    languageId = "java",
    treatsDeclarationAsDefinition = true,
    reportsReferencesForOverrideHierarchy = true,
  ),
  GO(
    languageId = "go",
    treatsDeclarationAsDefinition = false,
    reportsReferencesForOverrideHierarchy = true,
  ),
  RUST(
    languageId = "rust",
    treatsDeclarationAsDefinition = true,
    reportsReadinessViaServerStatus = true,
    additionalTokenTypes = setOf(SemanticTokenType.of("static"), SemanticTokenType.of("const")),
  ) {
    // Without a Cargo project, rust-analyzer only analyzes files that are listed as detached.
    // Such a file has no standard library, so uses inside macros like println! are not reported.
    //
    // Build scripts and procedural macros must both be off: a detached file has neither, and where
    // cargo is not installed, rust-analyzer retries fetching them forever and never becomes ready.
    override fun createInitializationOptions(sourceFile: Path): Map<String, Any> =
      mapOf(
        "detachedFiles" to listOf(sourceFile.toString()),
        "checkOnSave" to false,
        "cargo" to mapOf("buildScripts" to mapOf("enable" to false)),
        "procMacro" to mapOf("enable" to false),
        "cachePriming" to mapOf("enable" to false),
      )
  }, ;

  val interestingTokenTypes: Set<SemanticTokenType> =
    setOf(
      SemanticTokenType.VARIABLE,
      SemanticTokenType.PARAMETER,
      SemanticTokenType.FIELD,
      SemanticTokenType.FUNCTION,
      SemanticTokenType.METHOD,
      // JDTLS often classifies Java fields as "property" in its semantic tokens.
      SemanticTokenType.PROPERTY,
    ) + additionalTokenTypes

  open fun createInitializationOptions(sourceFile: Path): Map<String, Any>? = null

  fun isDefinition(token: LspSemanticToken): Boolean =
    token.isDefinition || (treatsDeclarationAsDefinition && token.isDeclaration)

  companion object {
    fun forFile(sourceFile: Path): LanguageServerProfile =
      when (sourceFile.extension.lowercase()) {
        "java" -> JAVA
        "cpp", "hpp" -> CPP
        "go" -> GO
        "rs" -> RUST
        else -> C
      }
  }
}
