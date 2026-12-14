package com.noshare.keyboard

/** A separate local English prefix index. It never queries the Chinese trie
 * or inspects editor contents. The proposed suffix is inserted only on tap.
 */
class EnglishWords {
    private val index = mutableMapOf<String, MutableList<String>>()

    init {
        val vocabulary = """
            hello help here hey home how happy have hope hear health history hotel house hours
            world work welcome what when where why who which would will want with well week was were water
            good great going game get give group green google getting glad got guess girl
            thank thanks the there this that they their them then these those think thing through three today
            tomorrow tonight together time take tell talk too try true two turn train travel tired team
            please people phone picture photo play place plan project program price payment private password
            personal post party problem parents police point power prepare pretty promise put public park
            amazing always after about another all and any anyone anything are around away ask again also
            answer apple application android account add address almost already american animal apartment
            appear area arrive as at august available autumn air airport above actually across agree along
            attention action activity age ahead allow alone among amount angry april art article attention
            baby back bad bank beautiful because become before begin believe best better big black book blue
            body both boy break bring business busy buy by bar base beach bed behind birthday box brother
            bus building below breakfast bring bag battery be bear between beyond bike ball born board
            can call come could care change check child children city close coffee computer contact continue
            cool country create car card class clear color company complete copy correct cost current customer
            camera cancel center chat chicken choose clean cloud common connection control course cut couple
            december did do does done down drive day dear different dinner direct doctor dog door download
            data date dark daughter deal delete design development difficult direction dream drink during
            early easy eat education email end english enjoy enough enter even evening ever every everyone
            everything example excellent excuse experience eye each earth east effect eight else event exactly
            family friend friends find first for free from feel food four five follow friday front full future
            face fall far fast favorite father february few file final finish fire flight floor focus forget
            fact form frame fun funny feature field fine fish flower force fresh
            go goodbye garden gift glass gold ground grow guide hand hard has head heart high hold hospital
            hot hour human idea important information internet into invite issue item image input inside interest
            january job join joy july june just keep key keyboard kind know knowledge last late learn leave left
            life like line little live local long look love language light let letter list listen lunch
            machine make many market may maybe me mean meet meeting message money month more morning most move
            much music must my main man map march matter mean menu might minute miss mobile monday mother
            movie myself name need new next night not now number nice nothing never news no north november
            office old once one online only open order other our out over october often okay option own
            question quick quite read ready real really right room run rain reach reason remember reply
            request research rest return road red report result same say see send set she should show small
            some someone something sometimes sorry speak start still stop such sure saturday save school screen
            search second security select service share shopping short side sign simple since sister sleep
            social software soon sound south space special street strong study sunday support system summer
            safe science september seven sit six size store student subject success switch
            text type test teacher technology than thought ticket title top town trust tuesday thursday trip
            understand under until update use user usually university up video view visit voice very value
            wait walk way weekend weather website while white without word write working wrong winter window
            watch wednesday west whether wish woman women year yes yesterday you your yourself young zoom zero
            account address afternoon airport birthday business cafe conference congratulations delivery
            dictionary document emergency exercise feedback flight health holiday language manual meeting
            network notebook offline package privacy problem product profile restaurant shopping station
            vacation welcome weekend website wedding wonderful yesterday
        """.trimIndent().split(Regex("\\s+")).distinct()
        for (word in vocabulary) for (size in 2 until word.length) {
            val matches = index.getOrPut(word.take(size)) { mutableListOf() }
            if (matches.size < 5) matches.add(word)
        }
    }

    fun suggestions(prefix: String): List<String> =
        index[prefix.lowercase()].orEmpty().map { prefix + it.drop(prefix.length) }
}
