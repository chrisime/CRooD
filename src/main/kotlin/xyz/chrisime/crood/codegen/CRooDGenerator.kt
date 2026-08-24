/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package xyz.chrisime.crood.codegen

import org.jooq.codegen.Generator
import xyz.chrisime.crood.config.CRooDConfig
import xyz.chrisime.crood.config.CRooDConfigurationLoader

internal interface CRooDGenerator : Generator {

    val configuration: CRooDConfig
        get() = CRooDConfigurationLoader.croodConfigOfUserDir

    companion object {
        internal fun getOptimisticLockMatcher(optimisticFields: Array<String>): (String) -> Boolean = { name ->
            if (optimisticFields.isEmpty()) {
                false
            } else {
                optimisticFields.any { it.toRegex().matches(name) }
            }
        }
    }

}
