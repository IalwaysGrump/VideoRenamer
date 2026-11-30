package com.videorenamer.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.videorenamer.R;
import com.videorenamer.model.VideoFile;
import java.util.ArrayList;
import java.util.List;

public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.VideoViewHolder> {
    private final List<VideoFile> videos = new ArrayList<>();

    public void setVideos(List<VideoFile> newVideos) {
        videos.clear();
        videos.addAll(newVideos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_video, parent, false);
        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        VideoFile video = videos.get(position);
        holder.name.setText(video.getName());
        holder.info.setText(video.getFormattedSize() + "  •  " + video.getMimeType());
    }

    @Override
    public int getItemCount() { return videos.size(); }

    static class VideoViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView info;

        VideoViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.videoName);
            info = itemView.findViewById(R.id.videoInfo);
        }
    }
}
