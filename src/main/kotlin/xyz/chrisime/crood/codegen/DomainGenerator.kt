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
import org.jooq.codegen.GeneratorStrategy
import org.jooq.codegen.JavaGenerator
import org.jooq.codegen.JavaWriter
import org.jooq.meta.Definition
import org.jooq.meta.TableDefinition
import org.jooq.tools.JooqLogger
import xyz.chrisime.crood.codegen.CRooDGenerator.Companion.getOptimisticLockMatcher

/**
 * jOOQ's built-in [JavaGenerator] already produces immutable POJOs with
 * `@ConstructorProperties`, validation annotations, nullable/non-null
 * annotations and optimistic-lock-aware records. The only remaining
 * CRooD-specific behaviour is to exclude optimistic-lock fields (version /
 * timestamp) from the secondary constructor, because the database manages
 * them (CRooDService leaves them null on insert).
 */
open class DomainGenerator : CRooDGenerator, JavaGenerator() {

    override fun generatePojoMultiConstructor(definition: Definition, out: JavaWriter) {
        if (definition !is TableDefinition) {
            log.warn("Other definition than TableDefinition not allowed")
            return
        }

        if (definition.primaryKey == null) {
            log.warn("No primary key found for %s, skipping domain generation.", definition.name)
            return
        }

        val versionMatcher = getOptimisticLockMatcher(definition.database.recordVersionFields)
        val timestampMatcher = getOptimisticLockMatcher(definition.database.recordTimestampFields)

        val versionColumns = definition.columns.count {
            versionMatcher(it.name) || timestampMatcher(it.name)
        }
        val allColumnsAreOptimisticLock = versionColumns == definition.columns.size

        if (allColumnsAreOptimisticLock) {
            generatePojoDefaultConstructor(definition, out)
        } else if (versionColumns > 0) {
            generatePojoMultiConstructorExcludingOptimistic(definition, out)
        } else {
            super.generatePojoMultiConstructor(definition, out)
        }
    }

    /**
     * Replicates jOOQ's multi-constructor but omits optimistic-lock columns so
     * the database (or CRooDService) owns version/timestamp.
     */
    private fun generatePojoMultiConstructorExcludingOptimistic(definition: TableDefinition, out: JavaWriter) {
        val versionMatcher = getOptimisticLockMatcher(definition.database.recordVersionFields)
        val timestampMatcher = getOptimisticLockMatcher(definition.database.recordTimestampFields)

        val strategy = getStrategy()
        val columns = definition.columns.filterNot {
            versionMatcher(it.name) || timestampMatcher(it.name)
        }

        val params = columns.joinToString(", ") { column ->
            val javaType = getJavaType(column.getType(resolver(out)), out)
            "${strategy.getJavaMemberName(column, GeneratorStrategy.Mode.POJO)} $javaType"
        }

        out.println("@%s({ [[%s]] })", out.ref("java.beans.ConstructorProperties"), columns.joinToString(", ") {
            "\"${strategy.getJavaMemberName(it, GeneratorStrategy.Mode.POJO)}\""
        })
        out.println("public ${strategy.getJavaClassName(definition, GeneratorStrategy.Mode.POJO)}($params) {")
        columns.forEach {
            out.println("this.${strategy.getJavaMemberName(it, GeneratorStrategy.Mode.POJO)} = ${strategy.getJavaMemberName(it, GeneratorStrategy.Mode.POJO)};")
        }
        definition.columns
            .filter { versionMatcher(it.name) || timestampMatcher(it.name) }
            .forEach {
                out.println("this.${strategy.getJavaMemberName(it, GeneratorStrategy.Mode.POJO)} = null;")
            }
        out.println("}")
    }

    private companion object {
        private val log: JooqLogger = JooqLogger.getLogger(DomainGenerator::class.java)
    }

}
