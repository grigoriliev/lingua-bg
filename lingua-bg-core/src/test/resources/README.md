The reduced видя example uses the lemma and two same-spelling forms from
BGLangTools revision 8548a53, BGLangTools/src/main/resources/res/dict.dat.
The decimal UIDs 1518603920, 1518866192 and 1518866320 retain the original
order. GrammarResourceTest models pronouns.dat and verbs.dat from the same
revision with short in-memory groups. The бивам group is synthetic and
exercises header inheritance. These tests require no external data.

dictionary.txt and empty.txt are hand-written UTF-8 fixtures with LF line
endings. dictionary.ser is a trusted snapshot of the first lexeme from
dictionary.txt created with Core b7b357c and Corretto 17.0.21.1 on Linux.
Review format and compatibility changes before replacing this baseline.
To regenerate from the repository root with the matching Core and probe,
run the following with JDK 17. Use a fresh JVM to reproduce IDs 1 and 2.

    cd lingua-bg-core
    mvn test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/runtime.cp
    java -cp "target/classes:target/test-classes:$(cat target/runtime.cp)" eu.ideya.lingua.bg.core.SnapshotProbe write src/test/resources/dictionary.ser

StressUtilsTest uses synthetic strings to characterize the unexported
core.util helper. On null, both finders return empty and the count and
string predicates throw NullPointerException. Empty text yields empty
finders, zero and false. Both ѝ and и followed by U+0300 count once at
index zero. Only ѝ passes the precomposed check. The letter finder returns
the first UTF-16 unit of the marked grapheme (ѝ and и respectively).
A consonant accent counts too. In 😀к\u0301\u0300а\u0301 all three marks
count and the first match returns к at UTF-16 offset 2.
