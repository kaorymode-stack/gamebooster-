package com.boost.gameboost

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.boost.gameboost.databinding.ItemGameBinding

class GameAdapter(
    private val onGameClick: (GameApp) -> Unit
) : ListAdapter<GameApp, GameAdapter.GameViewHolder>(DIFF) {

    class GameViewHolder(val b: ItemGameBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        GameViewHolder(ItemGameBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) {
        val game = getItem(position)
        holder.b.ivIcon.setImageDrawable(game.icon)
        holder.b.tvName.text = game.name
        holder.b.root.setOnClickListener { onGameClick(game) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<GameApp>() {
            override fun areItemsTheSame(a: GameApp, b: GameApp) = a.packageName == b.packageName
            override fun areContentsTheSame(a: GameApp, b: GameApp) = a == b
        }
    }
}