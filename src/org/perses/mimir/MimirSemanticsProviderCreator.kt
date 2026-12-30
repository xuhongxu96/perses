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
package org.perses.mimir

import com.google.common.flogger.FluentLogger
import org.perses.mimir.lsp.LanguageServerProfile
import org.perses.mimir.lsp.LspSemanticToken
import org.perses.mimir.lsp.MimirDependencyAnalyzer
import org.perses.util.ktInfo
import org.perses.util.shell.ShellCommandOnPath
import java.nio.file.Path
import kotlin.time.measureTimedValue

class MimirSemanticsProviderCreator(
  private val languageServer: ShellCommandOnPath,
  private val profile: LanguageServerProfile,
) : AbstractMimirSemanticProviderCreator() {
  override fun computeDefUseMap(
    sourceFilePath: Path,
  ): Map<LspSemanticToken, List<LspSemanticToken>> {
    val (defUseMap, duration) =
      measureTimedValue {
        MimirDependencyAnalyzer(
          languageServer = languageServer,
          sourceFile = sourceFilePath,
          profile = profile,
        ).use { analyzer ->
          analyzer.defUseMap
        }
      }
    logger.ktInfo {
      "Mimir language server analysis: server=${languageServer.fileName}, " +
        "language=${profile.languageId}, millis=${duration.inWholeMilliseconds}, " +
        "definitions=${defUseMap.size}, references=${defUseMap.values.sumOf { it.size }}"
    }
    return defUseMap
  }

  companion object {
    private val logger = FluentLogger.forEnclosingClass()
  }
}
