package no.nav.su.se.bakover.web.komponenttest

import dokument.domain.brev.Brevvalg
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeTypeOf
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.tid.fixedClock
import no.nav.su.se.bakover.domain.søknad.Søknad
import no.nav.su.se.bakover.domain.søknadsbehandling.LukketSøknadsbehandling
import no.nav.su.se.bakover.test.avvisSøknadMedBrev
import no.nav.su.se.bakover.test.fixedClock
import no.nav.su.se.bakover.test.fixedTidspunkt
import no.nav.su.se.bakover.test.getOrFail
import no.nav.su.se.bakover.test.persistence.DbExtension
import no.nav.su.se.bakover.test.persistence.TestDataHelper
import no.nav.su.se.bakover.test.søknad.søknadinnholdUføre
import no.nav.su.se.bakover.test.søknad.søknadsinnholdAlder
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.temporal.ChronoUnit
import javax.sql.DataSource

@ExtendWith(DbExtension::class)
internal class ReparerSøknadKomponentTest(private val dataSource: DataSource) {

    @ParameterizedTest
    @EnumSource(Sakstype::class)
    fun `søknad med reparert behandling kan avvises med vedtaksbrev`(sakstype: Sakstype) {
        val registrertTid = fixedTidspunkt.minus(10, ChronoUnit.MINUTES)
        val søknadsinnhold = when (sakstype) {
            Sakstype.ALDER -> søknadsinnholdAlder()
            Sakstype.UFØRE -> søknadinnholdUføre()
        }
        val (_, søknad) = TestDataHelper(dataSource, clock = registrertTid.fixedClock()).persisterJournalførtSøknadMedOppgave(
            fnr = søknadsinnhold.personopplysninger.fnr,
            søknadInnhold = søknadsinnhold,
        )

        withKomptestApplication(dataSource, clock = fixedClock) { app ->
            val behandling = app.services.søknad.opprettManglendeJournalpostOgOppgaveOgSøknadsbehandling().behandlingResultat.single().getOrFail()
            val command = avvisSøknadMedBrev(
                søknadId = søknad.id,
                brevvalg = Brevvalg.SaksbehandlersValg.SkalSendeBrev.Vedtaksbrev.MedFritekst(fritekst = "fritekst"),
            )

            app.services.lukkSøknad.lukkSøknad(command)

            val lukketSøknad = app.databaseRepos.søknad.hentSøknad(søknad.id)
                .shouldBeTypeOf<Søknad.Journalført.MedOppgave.Lukket.Avvist>()
            lukketSøknad.lukketTidspunkt shouldBe command.lukketTidspunkt
            lukketSøknad.lukketAv shouldBe command.saksbehandler
            lukketSøknad.brevvalg.shouldBeTypeOf<Brevvalg.SaksbehandlersValg.SkalSendeBrev.Vedtaksbrev.MedFritekst>()

            val lukketBehandling = app.databaseRepos.søknadsbehandling.hentForSøknad(søknad.id)
                .shouldBeTypeOf<LukketSøknadsbehandling>()
            lukketBehandling.id shouldBe behandling.id
            lukketBehandling.søknad.shouldBeTypeOf<Søknad.Journalført.MedOppgave.Lukket.Avvist>()
        }
    }
}
