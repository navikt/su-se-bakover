package person.domain

import arrow.core.Either
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.person.AktørId
import no.nav.su.se.bakover.common.person.Fnr

interface PersonOppslag {
    fun person(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Person>
    fun personMedSystembruker(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Person>

    /**
     * Henter person via systembruker uten å gå via cache. Brukes når vi agerer på en hendelse
     * (f.eks. folkeregisteridentifikator-endring) og må ha friske data fra PDL.
     */
    fun personMedSystembrukerUtenCache(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Person>
    fun bostedsadresseMedMetadataForSystembruker(
        fnr: Fnr,
        sakstype: Sakstype,
    ): Either<KunneIkkeHentePerson, AdresseopplysningerMedMetadata>
    fun personMedSkjermingOgKontaktinfo(
        fnr: Fnr,
        sakstype: Sakstype,
    ): Either<KunneIkkeHentePerson, PersonMedSkjermingOgKontaktinfo>
    fun aktørIdMedSystembruker(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, AktørId>
    fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Unit>

    fun borPåAdresse(borPåAdresseRequest: BorPåAdresseRequest, sakstype: Sakstype): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse>
}
