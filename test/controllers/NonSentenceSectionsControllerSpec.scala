/*
 * Copyright (C) 2025  Linked Ideal LLC.[https://linked-ideal.com/]
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package controllers

//import akka.actor.ActorSystem
//import akka.stream.Materializer
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import com.ideal.linked.toposoid.common.{TRANSVERSAL_STATE, TransversalState}
import com.ideal.linked.toposoid.knowledgebase.regist.rdb.model.NonSentenceSectionsRecord
//import io.jvm.uuid.UUID
import org.scalatest.BeforeAndAfterAll
import org.scalatestplus.play._
import org.scalatestplus.play.guice._
import play.api.Mode
import play.api.inject.Injector
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.test.Helpers._
import play.api.test._
import play.test.WithApplication
import com.ideal.linked.toposoid.common.security.RsaUtils
import com.ideal.linked.toposoid.protocol.model.redis.KeyValueStoreInfo
import com.ideal.linked.toposoid.common.ToposoidUtils
import com.ideal.linked.common.DeploymentConverter.conf

/**
 * Add your spec here.
 * You can mock out a whole application including requests, plugins etc.
 *
 * For more information, see https://www.playframework.com/documentation/latest/ScalaTestingWithScalaTest
 */
class NonSentenceSectionsControllerSpec extends PlaySpec with GuiceOneAppPerTest with Injecting with BeforeAndAfterAll {

  val as = ActorSystem()
  implicit val materializer:Materializer = Materializer(as)

  lazy val appBuilder: GuiceApplicationBuilder = new GuiceApplicationBuilder().in(Mode.Test)
  lazy val injector: Injector = appBuilder.injector()
  lazy val testUtils: TestUtils = injector.instanceOf[TestUtils]

  val apiToken = "hauApeYNdWgUg4Td0mT38d/TKx1hWX2QdbRc2kXPRi7iYIW9X+SmhnmivFuiPsLNOzaeIDPCpopZaMQE8JCkAA=="
  val transversalStateOnInitialState = TransversalState(userId="ossuser", username="guest", roleId=0, csrfToken = RsaUtils.encrypt("ossuser"+apiToken))
  val transversalState = TransversalState(userId="ossuser", username="guest", roleId=0, csrfToken = apiToken)
  val transversalStateJson = Json.toJson(transversalState).toString


  override def beforeAll(): Unit = {
   val tokenInfo = KeyValueStoreInfo(identifier = transversalState.userId, key = "TOPOSOID_API_TOKEN", value = "")
    val responseJson = ToposoidUtils.callComponent(
      Json.toJson(tokenInfo).toString(),
      conf.getString("TOPOSOID_IN_MEMORY_DB_WEB_HOST"),
      conf.getString("TOPOSOID_IN_MEMORY_DB_WEB_PORT"),
      "getData",
      transversalStateOnInitialState)        
    testUtils.createTable()
  }

  override def afterAll(): Unit = {
    val tokenInfo = KeyValueStoreInfo(identifier = transversalState.userId, key = "TOPOSOID_API_TOKEN", value = "")
    val responseJson = ToposoidUtils.callComponent(
      Json.toJson(tokenInfo).toString(),
      conf.getString("TOPOSOID_IN_MEMORY_DB_WEB_HOST"),
      conf.getString("TOPOSOID_IN_MEMORY_DB_WEB_PORT"),
      "removeData",
      transversalState)        
    testUtils.deleteAll("non_sentence_sections")
  }

  "HomeController POST(add, searchByDocument)" should {
    "returns an appropriate response" in new WithApplication(){

      val documentId = java.util.UUID.randomUUID().toString
      val controller: NonSentenceSectionsController = inject[NonSentenceSectionsController]
      val nonSentenceSectionsRecord:NonSentenceSectionsRecord = NonSentenceSectionsRecord(
        nonSentenceType = 0,
        documentId = documentId,
        pageNo = 1,
        nonSentence = "Edward Witten, Quantum field theory and the Jones polynomial, Commun. Math. Phys. 121,351-399 (1989) (euclid.cmp/1104178138).",
      )

      val fr = FakeRequest(POST, "/addNonSentenceSections")
        .withHeaders("Content-type" -> "application/json", TRANSVERSAL_STATE.str -> transversalStateJson)
        .withJsonBody(Json.toJson(nonSentenceSectionsRecord))
      val result = call(controller.add(), fr)
      status(result) mustBe OK

      val nonSentenceSectionsRecord2: NonSentenceSectionsRecord = NonSentenceSectionsRecord(
        nonSentenceType = 0,
        documentId = documentId,
        pageNo = -1,
        nonSentence = ""
      )

      val fr2 = FakeRequest(POST, "/searchNonSentenceSectionsByDocumentId")
        .withHeaders("Content-type" -> "application/json", TRANSVERSAL_STATE.str -> transversalStateJson)
        .withJsonBody(Json.toJson(nonSentenceSectionsRecord2))
      val result2 = call(controller.searchByDocumentId(), fr2)
      status(result2) mustBe OK

      val jsonResult: String = contentAsJson(result2).toString()
      val nonSentenceSectionsRecord3 = Json.parse(jsonResult).as[List[NonSentenceSectionsRecord]]

      assert(nonSentenceSectionsRecord.nonSentenceType == nonSentenceSectionsRecord3.head.nonSentenceType)
      assert(nonSentenceSectionsRecord.documentId == nonSentenceSectionsRecord3.head.documentId)
      assert(nonSentenceSectionsRecord.pageNo == nonSentenceSectionsRecord3.head.pageNo)
      assert(nonSentenceSectionsRecord.nonSentence == nonSentenceSectionsRecord3.head.nonSentence)

    }
  }
}