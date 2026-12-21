package net.kravos.vesti.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reddit can't be reached from CI, so the listing parser is checked against a recorded-shape sample. */
class SocialTest {
    private val src = Sources.of("reddit")!!

    private val sample = """
    {"kind":"Listing","data":{"children":[
      {"kind":"t3","data":{"id":"a1","title":"My cat &amp; the printer","subreddit":"funny","score":48211,"num_comments":900,
        "permalink":"/r/funny/comments/a1/my_cat/","url":"https://i.redd.it/a1.jpeg","created_utc":1766300000.0,"over_18":false,
        "stickied":false,"spoiler":false,"is_video":false,"post_hint":"image","domain":"i.redd.it","thumbnail":"https://b.thumbs.redditmedia.com/x.jpg",
        "preview":{"images":[{"source":{"url":"https://preview.redd.it/a1.jpeg?width=3000&s=1","width":3000,"height":4000},
          "resolutions":[{"url":"https://preview.redd.it/a1.jpeg?width=320","width":320,"height":426},
                         {"url":"https://preview.redd.it/a1.jpeg?width=960","width":960,"height":1280},
                         {"url":"https://preview.redd.it/a1.jpeg?width=1080","width":1080,"height":1440}]}]}}},
      {"kind":"t3","data":{"id":"a2","title":"Rollercoaster in the backyard","subreddit":"BeAmazed","score":1001,
        "permalink":"/r/BeAmazed/comments/a2/x/","url":"https://v.redd.it/a2","created_utc":1766301000,"is_video":true,
        "post_hint":"hosted:video","domain":"v.redd.it",
        "preview":{"images":[{"source":{"url":"https://external-preview.redd.it/a2.png","width":1280,"height":720},"resolutions":[]}]}}},
      {"kind":"t3","data":{"id":"a3","title":"Grandma learned video calls","subreddit":"MadeMeSmile","score":2,
        "permalink":"/r/MadeMeSmile/comments/a3/x/","created_utc":1766302000,"is_gallery":true,
        "gallery_data":{"items":[{"media_id":"m9"}]},"media_metadata":{"m9":{"s":{"u":"https://preview.redd.it/m9.jpg","x":1200,"y":1500}}}}},
      {"kind":"t3","data":{"id":"a4","title":"nsfw","subreddit":"funny","score":5,"permalink":"/r/funny/comments/a4/x/","over_18":true}},
      {"kind":"t3","data":{"id":"a5","title":"Mod post","subreddit":"funny","score":5,"permalink":"/r/funny/comments/a5/x/","stickied":true}}
    ]}}
    """.trimIndent()

    @Test fun parsesListing() {
        val a = Social.reddit(sample, src)
        assertEquals(3, a.size)
        val cat = a[0]
        assertEquals("My cat & the printer", cat.title)
        assertEquals("https://www.reddit.com/r/funny/comments/a1/my_cat/", cat.link)
        assertEquals("https://preview.redd.it/a1.jpeg?width=960", cat.image)
        assertEquals(0.75f, cat.ratio, 0.01f)
        assertEquals(48211, cat.score)
        assertEquals(1766300000000L, cat.published)
        assertEquals("r/funny · 48,2 hilj. glasova", cat.summary)
        assertEquals(Section.ZABAVA, cat.section)
        assertTrue("r/funny" in cat.tags)

        val vid = a[1]
        assertTrue("video" in vid.tags)
        assertEquals("https://external-preview.redd.it/a2.png", vid.image)
        assertEquals("r/BeAmazed · 1 hilj. glasova", vid.summary)

        val gal = a[2]
        assertEquals("https://preview.redd.it/m9.jpg", gal.image)
        assertEquals(0.8f, gal.ratio, 0.01f)
        assertEquals("r/MadeMeSmile · 2 glasa", gal.summary)
    }

    @Test fun popularOrderTakesTurns() {
        val a = Social.reddit(sample, src)
        val rss = (1..3).map { i -> a[0].copy(id = "b$i", sourceId = "boredpanda", score = 0, tags = emptySet(), published = 1766300000000L + i) }
        val order = Fun.order(a + rss).map { it.id }
        // biggest subreddit first, then the other streams, before anyone's second item
        assertEquals(Rss.hash("https://www.reddit.com/r/funny/comments/a1/my_cat/"), order[0])
        assertEquals("b3", order[3])
        assertEquals("b2", order[4])
    }

    @Test fun votes() {
        assertEquals("1 glas", Social.votes(1))
        assertEquals("3 glasa", Social.votes(3))
        assertEquals("12 glasova", Social.votes(12))
        assertEquals("845 glasova", Social.votes(845))
        assertEquals("12,3 hilj. glasova", Social.votes(12345))
        assertEquals("1,2 mil. glasova", Social.votes(1_200_000))
    }
}
