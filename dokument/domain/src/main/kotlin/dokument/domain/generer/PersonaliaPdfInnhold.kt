package dokument.domain.generer

import dokument.domain.BrevCommand
import person.domain.Person

data class PersonaliaPdfInnhold(
    val fødselsnummer: String,
    val fornavn: String,
    val etternavn: String,
    val saksnummer: Long,
) {
    companion object {
        fun lagPersonalia(command: BrevCommand, person: Person) = PersonaliaPdfInnhold(
            fødselsnummer = command.fødselsnummer.toString(),
            saksnummer = command.saksnummer.nummer,
            fornavn = person.navn.fornavn,
            etternavn = person.navn.etternavn,
        )
    }
}
